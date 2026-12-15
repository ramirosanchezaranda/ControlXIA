package com.controlxia.app.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import com.controlxia.app.diagnostics.AgentLog
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.vosk.Recognizer

/**
 * El oído del modo en vivo (Vosk, en el teléfono, sin internet). A diferencia
 * de [VoskWakeWordEngine] no se corta al oír algo: sigue escuchando. Con una
 * gramática cerrada ([LiveCommands.PHRASES]) reconoce los comandos cortos al
 * instante; lo que no es un comando se vuelve a decodificar con el vocabulario
 * completo y, si parece un pedido (o, mientras Beto trabaja, una corrección),
 * se entrega como [onRequest]. Su nombre sigue funcionando ([onDetected]).
 *
 * [working]: Beto está haciendo un pedido; solo se oyen "esperá", "seguí",
 * "pará" y correcciones.
 */
class VoskLiveEngine(
    context: Context,
    private val phrase: String,
    private val sensitivity: Float,
    private val working: Boolean,
    private val agentName: String,
    private val numbersVisible: () -> Boolean,
    private val onCommand: (LiveCommands.Live, String) -> Unit,
    private val onRequest: (String) -> Unit,
) : WakeWordEngine {

    private val appContext = context.applicationContext

    @Volatile
    private var listener: Listener? = null

    override fun start(onDetected: () -> Unit, onError: (String, Boolean) -> Unit, onReady: () -> Unit) {
        if (listener?.isAlive == true) return
        listener = Listener(onDetected, onError, onReady).also { it.start() }
    }

    override fun stop() {
        val current = listener ?: return
        listener = null
        current.finish()
        if (Thread.currentThread() !== current) runCatching { current.join(JOIN_TIMEOUT_MS) }
    }

    override fun release() = stop()

    private inner class Listener(
        private val onDetected: () -> Unit,
        private val onError: (String, Boolean) -> Unit,
        private val onReady: () -> Unit,
    ) : Thread("xia-live") {

        @Volatile
        private var active = true

        fun finish() {
            active = false
        }

        private fun fail(message: String, transient: Boolean) {
            if (!active) return
            active = false
            onError(message, transient)
        }

        @SuppressLint("MissingPermission")
        override fun run() {
            VoskModelStore.enter()
            var recorder: AudioRecord? = null
            var echo: AcousticEchoCanceler? = null
            var grammar: Recognizer? = null
            var free: Recognizer? = null
            try {
                val model = try {
                    VoskModelStore.get(appContext)
                } catch (e: Exception) {
                    return fail(e.message ?: "No se pudo cargar el modelo de voz", false)
                }
                if (!active) return
                val nameWords = WakePhraseResolver.resolve(phrase) { VoskModelStore.hasWord(model, it) }.orEmpty()
                val source = if (working) LiveCommands.WORKING_PHRASES else LiveCommands.PHRASES
                val usable = LiveCommands.usable(source) { VoskModelStore.hasWord(model, it) }
                val json = JsonArray(
                    (usable + listOfNotNull(nameWords.takeIf { it.isNotEmpty() }?.joinToString(" ")) + LiveHearing.UNKNOWN)
                        .map { JsonPrimitive(it) },
                ).toString()
                grammar = Recognizer(model, RATE.toFloat(), json)
                grammar.setWords(true)
                free = Recognizer(model, RATE.toFloat())
                recorder = openRecorder() ?: return fail("No se pudo abrir el micrófono", true)
                if (working && AcousticEchoCanceler.isAvailable()) {
                    echo = runCatching { AcousticEchoCanceler.create(recorder.audioSessionId) }.getOrNull()
                    runCatching { echo?.enabled = true }
                }
                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    return fail("El micrófono está ocupado por otra app", true)
                }
                onReady()
                AgentLog.add("EN VIVO oyendo ${usable.size} frases${if (working) " (trabajando)" else ""}")

                val minConfidence = 0.85 - 0.3 * sensitivity.coerceIn(0f, 1f)
                val chunk = ShortArray(RATE / 10)
                val utterance = ShortArray(RATE * MAX_UTTERANCE_S)
                var length = 0
                while (active) {
                    val n = recorder.read(chunk, 0, chunk.size)
                    if (n < 0) return fail("Se cortó la lectura del micrófono ($n)", true)
                    if (n == 0) continue
                    // El audio desde el último silencio, por si hay que decodificarlo libre.
                    if (length + n > utterance.size) length = 0
                    System.arraycopy(chunk, 0, utterance, length, n)
                    length += n
                    if (!grammar.acceptWaveForm(chunk, n)) continue
                    val verdict = LiveHearing.decide(
                        grammar.result, nameWords, minConfidence, working, agentName, numbersVisible(),
                    )
                    val audio = utterance.copyOf(length)
                    length = 0
                    when (verdict) {
                        LiveHearing.Verdict.Nothing -> Unit
                        LiveHearing.Verdict.Name -> {
                            active = false
                            onDetected()
                        }
                        is LiveHearing.Verdict.Command -> onCommand(verdict.live, verdict.text)
                        LiveHearing.Verdict.Other -> {
                            if (audio.size < MIN_REQUEST_SAMPLES) continue
                            free.acceptWaveForm(audio, audio.size)
                            val text = LiveHearing.freeText(free.finalResult)
                            val accept = if (working) LiveCommands.correction(text) != null
                            else LiveCommands.looksLikeRequest(text, agentName)
                            if (accept) onRequest(text)
                        }
                    }
                }
            } catch (e: SecurityException) {
                fail("Falta el permiso de micrófono", false)
            } catch (e: Exception) {
                fail(e.message ?: "Se cortó la escucha", true)
            } finally {
                runCatching { echo?.release() }
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                runCatching { grammar?.close() }
                runCatching { free?.close() }
                VoskModelStore.exit()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openRecorder(): AudioRecord? {
        val minBuffer = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) return null
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuffer, RATE * 2),
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return null
        }
        return recorder
    }

    private companion object {
        const val RATE = WakePhraseDetector.SAMPLE_RATE
        const val MAX_UTTERANCE_S = 12
        const val JOIN_TIMEOUT_MS = 1_500L

        /** Menos de ~0,6 s de audio no es un pedido (un ruido, una tos). */
        const val MIN_REQUEST_SAMPLES = RATE * 6 / 10
    }
}
