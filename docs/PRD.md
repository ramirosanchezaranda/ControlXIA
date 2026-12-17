# ControlXIA — PRD y contexto del proyecto

Documento vivo: qué es la app, qué hace hoy, por qué se decidió cada cosa, cómo se compila y entrega, y qué falta. Sirve para retomar el trabajo sin perder contexto (por ejemplo, después de que se resuma una conversación larga). **Actualizarlo en cada versión.**

Última actualización: versión **0.22.1** (versionCode 29), diciembre de 2026.

---

## 1. El producto

**ControlXIA** es un asistente de voz para Android, en **español rioplatense (voseo)**. El usuario lo llama **«Beto»** (el nombre se elige en la app). Escucha siempre la palabra de activación sin internet (Vosk) y hace en el teléfono lo que se le pide: mensajes, audios y videos de WhatsApp, llamadas, alarmas, apps, capturas, notas, teles y compus de la casa. La IA (LLM) es opcional y solo responde preguntas o traduce pedidos raros a frases que la app ya sabe hacer: **la app tiene que ser lo más independiente posible del LLM**.

### Usuario y dispositivo

- Usuario único (dueño del repo, `ramirosanchezaranda`), hispanohablante de Argentina.
- Teléfono: **OPPO Reno 12 F 5G (CPH2637), ColorOS, Android 16 (API 36)**. ColorOS cierra apps a la fuerza y apaga la accesibilidad: hay guías y arreglos específicos (ver `A11yHealth`, `PermissionManager.oemSteps`).
- Casa: **teles con Android TV / Google TV** y **dos PC con Windows**. Sin electrodomésticos inteligentes.
- Distribución: **APK arm64 dentro de un .zip**, instalado a mano (no Play Store). Al usuario **no le importa reinstalar** si cambia la firma.

### Preferencias que guían las decisiones

- Respuestas y textos de la app en español rioplatense, cortos y claros.
- Que todo lo cotidiano ande sin IA ni internet.
- Gestos: el usuario quiere señas **claras e identificables**; odia que se activen solas. Hoy: índice arriba/abajo para reels, puño para pausa (ver §4.4).
- Privacidad con el teléfono bloqueado: eligió la opción **huella** (b); también "solo mi voz, con una contraseña".
- Quiere diagnósticos copiables ("Copiar diagnóstico") para mandar cuando algo falla.

---

## 2. Cómo se trabaja (para el asistente que programa)

- Repo **público** `ramirosanchezaranda/ControlXIA`, rama de trabajo **`claude/voice-control-app-planning-f1uhhu`**. Commit y push siempre a esa rama. **No abrir PRs** salvo que se pida.
- **Nunca commitear secretos**: `keystore.properties` y `*.jks` están en `.gitignore`. No poner identificadores de modelos en commits ni PRs.
- Mensajes de commit en español, con el formato "X.Y.Z: resumen" y al final las líneas de atribución que pide el entorno.
- Entrega de cada versión:
  1. Subir `versionCode` y `versionName` en `app/build.gradle.kts`.
  2. `./gradlew testDebugUnitTest lintDebug assembleDebug -Pcontrolxia.abis=arm64-v8a -q` (pruebas + lint sin errores + APK).
  3. Commit, push.
  4. Zip del APK (`ControlXIA-X.Y.Z.apk` adentro) en la carpeta de entregas del scratchpad y mandarlo con SendUserFile.
  5. Responder en español: qué cambió, cómo usarlo, qué no se pudo probar (no hay teléfono en el entorno: todo se prueba con pruebas unitarias y capturas).
  6. **Resumen técnico** al final de la respuesta (preferencia del usuario desde la 0.20.0, para todos sus proyectos): archivos y clases nuevos o tocados, funciones clave, cómo se organizó el código (lógica sin Android / Android / dónde se enchufa) y pruebas nuevas.
- Entorno de compilación (contenedor):
  - SDK en `/root/android-sdk` (`local.properties` → `sdk.dir`), JDK 21.
  - Maven Central a veces da 429: hay un init script en `~/.gradle/init.d/mirror.gradle` que **reemplaza** `mavenCentral()` por `https://maven-central.storage-download.googleapis.com/maven2/` (si solo se agrega al final, Gradle prueba antes Maven Central y el 429 tumba el build). Se agrega con `settingsEvaluated`, porque el proyecto usa repositorios de `settings.gradle.kts`.
  - Firma debug en `~/.android/debug.keystore` (SHA-256 del certificado actual `e403b419…67453b`). Si el contenedor se reinicia se pierde y cambia la firma: avisar al usuario que hay que desinstalar e instalar.
  - Capturas de pantallas (Robolectric): `./gradlew testDebugUnitTest -Pscreenshots=true -Probolectric.repo=https://maven-central.storage-download.googleapis.com/maven2/ --tests "com.controlxia.app.ui.ScreenshotTest.<nombre>"` → `app/build/screenshots`. Las pantallas internas se envuelven en `OnBackground` para ver el fondo real.
  - Bloqueados en el sandbox: alphacephei.com, huggingface.co (el teléfono sí llega) y bajar PowerShell. storage.googleapis.com anda.
- Estilo de código: Kotlin + Compose; comentarios y nombres en español como el resto; la lógica que decide va **sin Android** y con pruebas (ver `docs/ARCHITECTURE.md`).

---

## 3. Arquitectura (resumen)

Detalle en `docs/ARCHITECTURE.md`. Paquetes en `app/src/main/java/com/controlxia/app/`:

| Paquete | Qué tiene |
|---|---|
| `brain/` | Entender y decidir: `TaskPlanner` (varios pasos sin IA), `DirectCommands`, `LocalSkills`, `LlmPlanner`, `MessageEdit` (corregir el mensaje de palabra), `Confirmation` (`PendingAction` con mensaje editable), `StepTitles`, `PlanRunner`, `CommandProcessor` (orquesta), `ToolRegistry` (herramientas), proveedores de LLM, `LocalNetwork`. |
| `actions/` | Hacer cosas: accesibilidad (`Nodes`, `Gestures`, `ScreenControl`, `AppUi`, `ChatUi`, `WhatsAppUi`), la espera de pantalla (`ScreenSettle` + `SettleDetector` sin Android), el lienzo (`ScreenCanvas` + `CanvasLayout` sin Android), `AudioMessage` (M4A), `VideoMessage`, `Screenshots`, `NotesStore`, `PrivateGate`, alarmas, cámara del sistema, llamadas. |
| `voice/` | Escuchar y hablar: `SpeechGate`, `WakePhraseDetector`, `VoskWakeWordEngine`, `AndroidSpeechToText` (con `ListenOptions`: pistas, "sí" rápido, aviso de listo), `SpeechHints`, `Speaker`, `Feedback`, señas (`HandSigns`, `AirGestures`, `HandMotion`, `FaceSigns`, `HandAnalyzer`), `WaveDetector`, `VoiceId`/`VoicePrint`, ajustes. |
| `service/` | Segundo plano: `WakeWordService` (escucha y conversación), `HandsWatchService` (cámara de señas y videos), `WaveGestures` (proximidad), `GesturePause` (lo pausado por un gesto, compartido), `XiaAccessibilityService`, `ListeningPolicy`, receptores. |
| `iot/` | La casa: `HomeCommands`/`HomeLinks` (sin Android), protocolo de teles Android (`Proto`, `AtvMessages`, `SelfSignedCert`, `AndroidTv`, `ClientIdentity`, `TvDiscovery`), compus (`PcProtocol`, `PcAgent`, `WakeOnLan`), `HomeDevices`, `HomeController`. |
| `permissions/` | `PermissionManager`, `A11yHealth` (control de apps apagado o trabado). |
| `ui/` | Compose: Inicio, Explorar, Actividad, Ajustes y pantallas internas (Permisos, Asistente y activación, Voz, Cerebro, Casa, prueba de gestos). |
| `diagnostics/` | `AgentLog`, `GestureDiagnostics` ("Copiar diagnóstico"), `PowerStats` (cuánto trabajaron el reconocedor y la cámara), `SpeedStats`/`SpeedLog` (cuánto tardó cada pedido y cada paso). |
| `pc/` (raíz del repo) | `ControlXIA-PC.ps1`: programita para Windows (ASCII puro, PowerShell 5.1). |

Camino de un pedido: palabra de activación (Vosk, con compuerta de volumen) → reconocedor de Google (`es-AR`) → `CommandProcessor`: confirmación pendiente / corrección → despedida → **casa** (`HomeController`) → `TaskPlanner` (varios pasos) → comandos directos → habilidades locales → LLM (planificador o, si se activa, agente) → acciones → respuesta por voz y en pantalla.

---

## 4. Funciones (estado actual)

### 4.1 Voz
- Palabra de activación offline (Vosk, modelo chico es 0.42, ~39 MB que se baja desde la app). `SpeechGate` no deja trabajar al reconocedor en silencio, y con sonido de fondo constante (tele, música; ~20 s) pide superar 1,6× el promedio reciente.
- Pedido con el reconocedor de Google; en Android 13+ con **pistas** (`EXTRA_BIASING_STRINGS`: nombre, "IA", apps, contacto y palabras del mensaje pendiente).
- Esperando un sí/no: un **"sí" claro se toma al instante** (resultado parcial estable 300 ms); un "no" espera 1 s por si sigue ("no, ponele…"). El tono suave suena **cuando el micrófono ya escucha** (`onReadyForSpeech`).
- Conversación sin repetir el nombre; "pará" frena (Vosk con palabras de frenar mientras habla o trabaja).

### 4.2 Pedidos y confirmaciones
- `TaskPlanner`: "entrá a Mercado Libre, buscá zapatillas, ordená de menor a mayor, sacá captura de los 4 más baratos y guardalo en una nota", "abrí el chat de Juan, escribile hola y mandalo"… sin IA.
- Todo lo que manda, compra, borra o llama pide **"sí"** (lo decide el código). Mensajes **corregibles de palabra**: "cambiá guía por IA", "no es X, es Y", "no, ponele…", "agregale…", "sacale…" (`MessageEdit`).
- Privado con el teléfono bloqueado (leer/mandar/llamar): No / **Huella** / Mi voz (contraseña + voz, `VoiceId`) / Siempre.

### 4.3 WhatsApp
- Mensajes por número o por nombre (grupos). Audios: grabados (micrófono común) o con la voz del asistente, **M4A comprobado** (antes OGG/Opus llegaba mudo), volumen normalizado, WAV de respaldo, no manda silencio.
- **Videos con gestos** (0.16): en un chat, ✊ sostenido graba con la cámara de adelante (CameraX VideoCapture junto al análisis), ✊ otra vez termina (máx. 1 min; si la cámara no puede grabar y mirar a la vez, graba 20 s sola), pregunta y lo manda. La escucha del nombre suelta el micrófono mientras graba.

### 4.4 Gestos con la cámara (`HandsWatchService`, `AirGestures`)
Esquema actual (0.18, elegido por el usuario):

| Seña | Hace |
|---|---|
| ☝️ índice arriba (0,5 s) | Reel/Short/TikTok siguiente (deslizamiento "de dedo" por accesibilidad) |
| 👇 índice abajo | Anterior |
| 👉 👈 índice al costado | Foto o historia |
| ✊ puño (~0,6 s) | Pausa o sigue (apps de videos: botón; fuera: solo pausa lo que suena y reanuda lo pausado por gesto) · en un chat de WhatsApp: graba video |
| 👍 | Me gusta (solo en apps de videos) |
| ✌️ | Pausa y escucha |
| 🙌 dos palmas | Pausa y pregunta |
| Guiño/asentir, negar, 👍/👎 | Sí / no a una pregunta |

Historia y por qué: la palma (deslizar en el aire y "palma quieta = pausa") **se descartó** porque se confundía con la mano que usa el teléfono. El dedo antes contaba dos veces (al soltarlo se veía "abajo"): ahora hay que volver a una mano neutra, hay 1 s entre señas y el sentido contrario se ignora 2 s. Filtros anti-falsos: mano **entera y a 30–50 cm** (`HandSigns.isPresented`), seña **segura** para 👍/✌️ (`isSure`), **no se miran señas mientras se usa el teléfono** (toques/texto/scroll por accesibilidad, +2,5 s). Bloqueado: con música, el dedo cambia de tema o volumen y el puño pausa; sin música la cámara no mira (el desbloqueo facial usa la cámara frontal). Desde 0.19: tras pausar con ✊ la cámara mira 45 s más (para seguir), cada seña bloqueado deja la pantalla 5 s más, la cámara espera 3 s al prenderse la pantalla bloqueada (desbloqueo facial), y bloqueado solo los toques cuentan como "usando el teléfono". Sin manos 20 s: reposo profundo (2 análisis/s y cámara a ≥ 5 fps si la cámara lo permite). La cámara mira con video/música, app de videos o WhatsApp adelante, pregunta pendiente o "Con cualquier app".

### 4.5 Gestos con el sensor de proximidad (`WaveGestures`)
Pantalla apagada incluida (sensor "sip3535 ps" que despierta): 👋 prende la pantalla, 👋👋 escucha, ✋ tapar 1 s pospone la alarma, frena al asistente o pausa el video. **✋↑ tapar y soltar** (1–2,5 s tapado, antes ≥ 2 s destapado; solo bloqueado o pantalla apagada; si el "tapar" no hizo otra cosa): pausa la música o sigue lo pausado por un gesto (`GesturePause`, ventana 10 min, compartido con el ✊ de la cámara). Guardas: llamadas, bolsillo (hay que soltar), horizontal.

### 4.6 Casa (0.17)
- Teles Android/Google TV con el protocolo del control remoto de Google (vinculación con código de 6 caracteres, certificado propio, huella de la tele guardada). Prender/apagar según estado, volumen, pausa, apps (Netflix, YouTube, Disney+, Prime, Max, Spotify…).
- PCs Windows: `pc/ControlXIA-PC.ps1` (tarea al iniciar sesión, código de vinculación, pedidos firmados HMAC con hora y nonce; apagar/reiniciar con "sí", suspender, bloquear, volumen, abrir páginas). Prender con Wake-on-LAN (mejor por cable).
- Voz: "prendé la tele (del living)", "poné Netflix en la tele", "apagá la compu". Ajustes → Casa.

### 4.7 Salud y diagnóstico
- **Velocidad (0.20)**: tras tocar, escribir, desplazar o abrir algo, Beto ya no duerme una pausa fija (700–2.500 ms): espera a que la pantalla de la otra app se quede quieta (`ScreenSettle`/`SettleDetector`: 250 ms sin avisos; 400 ms si no avisó nada; nunca más que la pausa de antes). Los avisos de contenido (`TYPE_WINDOW_CONTENT_CHANGED`, cada 60 ms) se prenden con `XiaAccessibilityService.watchContent()` solo 8 s después de cada acción. Si ColorOS no los deja o no llegan (8 acciones seguidas sin avisos), vuelve a las pausas fijas 10 min. `SpeedStats` mide cada pedido y paso: líneas `VELOCIDAD` en el registro y «Velocidad: …» en el diagnóstico.
- `A11yHealth`: detecta control de apps apagado (ColorOS) o trabado; aviso en Inicio, notificación (id 1004) y guía; con `WRITE_SECURE_SETTINGS` por adb se reprende solo.
- "Copiar diagnóstico" (Ajustes → Asistente y activación): estado de servicios, cámara, sensor, consumo (`PowerStats`: % del tiempo que trabajó el reconocedor, con ruido de fondo, minutos de cámara y cuadros) y registro de MANOS/SALUDOS/GESTO/ACCESIBILIDAD y ESCUCHA (ruido de fondo).

### 4.8 En pantalla: el lienzo (0.21)
- **Dedo fantasma**: antes de tocar algo con accesibilidad (`Nodes.tap`), un puntero de mouse con el nombre del asistente se desliza hasta el botón, un anillo se achica y recién ahí toca. Ajuste «Velocidad del dedo»: Tranquilo / Normal / Sin dedo (`FingerSpeed`). No pasa en los gestos en el aire (`Gestures.tap`).
- **Lista de pasos** en pedidos de 2 pasos o más (`StepTitles` + `PlanRunner`), tildándose; marca el que falló. **Subtítulos** de lo que dice Beto (opcional, enmascarados con el teléfono bloqueado).
- `ScreenCanvas` es **una** ventana `TYPE_ACCESSIBILITY_OVERLAY` que no se puede tocar; se esconde en las capturas, vence sola y se limpia al desconectarse la accesibilidad. `CanvasLayout` (sin Android) decide dónde van los carteles y la lista.
- «Podés controlar mi pantalla» (`DirectCommands.ScreenAbout`): contesta que sí y muestra el dedo; antes el modelo respondía «controlar pantalla no está soportado» porque el prompt no sabía del control de pantalla.

### 4.9 Modo en vivo (0.22)
- «Modo en vivo» (voz, burbuja mantenida o Ajustes → Modo en vivo): `VoskLiveEngine` oye una lista cerrada de comandos cortos sin el nombre y sin internet (`LiveCommands`: arriba/abajo/izquierda/derecha, atrás, inicio, tocá N, otra vez, volumen, números, pausa/seguí/pará, más rápido/despacio, salí). Se hacen al instante y en silencio (`CommandProcessor.runDirect`).
- Lo que parece un pedido («abrí el chat de Juan») se decodifica libre y sigue el camino normal; mientras trabaja: «esperá»/«seguí» (`PlanControl`), «no, …» corrige (`CommandProcessor.correct`), tu toque pausa (`TouchJudge`), «pará», burbuja o volumen ×2 frenan. Se cierra solo (`LiveSession`, 1–10 min).

---

## 5. Batería (lo que hay y lo que se investigó)

Hecho: compuerta de volumen antes de Vosk (0.19: modo "lleno" con tele/música), `ListeningPolicy` (pausa con pantalla apagada y batería baja/ahorro, opcional siempre), cámara solo cuando hace falta y a la menor tasa ≥ 15 fps, análisis espaciado sin manos (0.19: reposo profundo a 2/s y cámara a ≥ 5 fps), animaciones a 20–30 fps, wake locks con tope, medición en el diagnóstico (`PowerStats`).

Investigado (oct 2026): el micrófono siempre abierto en Android de terceros no puede usar el DSP de palabra clave (`AlwaysOnHotwordDetector` es solo para el asistente predeterminado con modelos del fabricante), así que el costo es CPU: hay que evitar que el reconocedor trabaje con ruido constante. La cámara gasta más cuanto más cuadros por segundo y tiempo prendida: bajar fps cuando no hay manos. Los sensores "on-change" (proximidad) casi no gastan; los de movimiento conviene registrarlos solo cuando hacen falta. Wake locks: siempre en servicio en primer plano, con nombre fijo y liberados en `finally`.

---

## 6. Pendiente / ideas

- **Próximo: «Beto en vivo»** (lo mejor de Skydive de OpenAI en el teléfono): plan completo en [`docs/PLAN_EN_VIVO.md`](PLAN_EN_VIVO.md), 6 fases de 0.20.0 a 0.25.0. **Fases 1 a 3 hechas** (0.20.0: esperas por avisos + velocidad; 0.21.0: el lienzo; 0.22.0: modo en vivo). Sigue la **fase 4: modo enseñar** (0.23.0), y después recetas aprendidas mirando, OCR/visión y agente más ágil, más una prueba opcional en tiempo real. Lo implementa Claude Sonnet, una fase por versión.
- **Probar 0.22.0 en el OPPO**: decir «modo en vivo»; «abajo» ×5 en una lista, «atrás», «tocá cinco» tras «mostrá los números», «otra vez»; un pedido de varios pasos con «esperá»/«seguí» y «no, buscá …»; tocar la pantalla mientras trabaja (debe pausar) y mirar en «Copiar diagnóstico» la línea «En vivo: … toques tuyos / de Beto ignorados»; «salí». Ver si el reconocimiento con el modelo chico anda con la tele de fondo y si el volumen ×2 llega (apagado por defecto).
- **Probar 0.21.0 en el OPPO**: decir «podés controlar mi pantalla» (tiene que contestar que sí y mostrar el dedo yendo a tres lugares), «mostrá los números» → «tocá 5» (se ve el dedo antes del toque), un pedido de varios pasos (lista que se va tildando) y Ajustes → Asistente y activación → «En pantalla» (velocidad del dedo, lista de pasos, respuestas escritas). Mirar si la ventana se ve bien sobre ColorOS (barra de estado, cámara, teclado) y si la velocidad «Sin dedo» devuelve los tiempos de la 0.20. Pendiente chico: captura Robolectric de la sección «En pantalla».
- **Probar 0.20.0 en el OPPO**: en "Copiar diagnóstico" mirar «Espera de pantalla: …» (si dice «pausas fijas», ColorOS no deja mandar avisos de contenido y la espera vuelve a ser la de antes) y «Velocidad: …»; correr el banco de pruebas de `PLAN_EN_VIVO.md` §10 (la columna «antes» pide la 0.19.0 con cronómetro).
- Ver en un diagnóstico real de la 0.19: si la cámara frontal del OPPO acepta < 15 fps (línea "cámara prendida a N cuadros/s, en reposo M"), cuánto trabaja el reconocedor con la tele, y si ✋↑ se dispara solo en el bolsillo.
- Ideas de batería no hechas: horario nocturno sin escuchar (opcional), girar el teléfono boca abajo para pausar/posponer (acelerómetro solo mientras suena algo).
- Probar en el teléfono: vinculación de teles, script de Windows (no se pudo correr), gesto del video, nuevas señas con el dedo.
- Casa: Wake-on-LAN para teles (falta la MAC), Home Assistant si algún día hay aparatos.
- Voz: voces offline más naturales (Piper/Kokoro vía sherpa-onnx) — VoiceStudio no sirve (app de escritorio AGPL, dictado en vivo solo en inglés).
- `HandMotion` (deslizar con la palma) quedó sin uso para detectar; su enum `Swipe` se usa para las acciones.

---

## 7. Historial de versiones (resumen)

| Versión | Qué trajo |
|---|---|
| 0.11.0 | Menos batería, código ordenado |
| 0.12.0 / 0.12.1 | Saludar al teléfono (proximidad); privacidad bloqueado; ajustes OPPO |
| 0.13.0 | Pedidos de varios pasos sin IA; tu voz con contraseña; sí/no con gestos |
| 0.14.0–0.14.2 | Gestos "de dedo" reales por accesibilidad; diagnóstico; control de apps que avisa; palma (luego descartada) |
| 0.15.0 | Audios M4A que se escuchan; "sí" al instante; corregir el mensaje de palabra |
| 0.16.0 / 0.16.1 | Videos en WhatsApp con ✊ y planes B |
| 0.17.0 / 0.17.1 | Casa: teles Android y PCs Windows; señas que no se activan solas |
| 0.18.0 | ☝️/👇 para reels, ✊ pausa, sin palma |
| 0.19.0 | Batería (compuerta con tele/música, cámara en reposo profundo, consumo en el diagnóstico); bloqueado: ✋↑ tapar y soltar para la música, ✊ que sigue lo pausado, pantalla que dura entre señas, espera al desbloqueo facial |
| 0.20.0 | «Beto en vivo» fase 1: esperas por avisos de la pantalla en vez de pausas fijas, velocidad medida por pedido y paso en el diagnóstico, banco de pruebas de velocidad |
| 0.21.0 | «Beto en vivo» fase 2, el lienzo: dedo fantasma (mouse con nombre) antes de cada toque, lista de pasos, subtítulos, ajustes «En pantalla»; «podés controlar mi pantalla» ya no dice que no está soportado |
| 0.22.0 | «Beto en vivo» fase 3, modo en vivo: comandos cortos sin nombre al instante (Vosk con gramática), pausar/seguir/corregir un pedido, tu toque lo pausa, empezar mientras hablás, frenar con el volumen ×2 (opcional) |
| 0.22.1 | Pruebas: calculadora (números hablados «treinta y cinco», «sesenta»… ahora entendidos), TaskCheck, WakePhraseResolver, memoria con reloj inyectable |
