# Palabra de activación con Vosk

La app se despierta cuando decís el **nombre que le pusiste** (por defecto "Xia"). El reconocimiento corre entero en el teléfono con [Vosk](https://github.com/alphacep/vosk-api) (Apache 2.0) y su modelo en español: no hace falta cuenta ni clave, y el audio no sale del teléfono. Solo se necesita internet una vez, para bajar el modelo de voz.

## Cómo funciona

1. **Modelo.** La app descarga `vosk-model-small-es-0.42` (39 MB) desde el sitio de Vosk la primera vez (botón en el onboarding, el panel o los ajustes) y lo instala en el almacenamiento interno (~60 MB). Mientras la escucha está activa lo mantiene en memoria (~110 MB).
2. **Nombre → palabras del modelo.** Vosk solo reconoce palabras de su vocabulario. `WakePhraseResolver` busca el nombre tal cual y, si no está, prueba escrituras que suenan igual (sin tilde, x→s, k→c, v→b, ll→y, th→t…) o lo parte en dos palabras conocidas. De 57 nombres comunes de asistentes y personas, 56 están tal cual; ejemplos resueltos: "Xiomara" → "sio mara", "Mikaela" → "micaela", "Cristhian" → "cristian", "Yazmín" → "yasmin". Si no encuentra forma (ej. "Xochitl"), los ajustes piden escribirlo como suena.
3. **Escucha liviana.** `WakePhraseDetector` le pasa el micrófono a un reconocedor limitado a una gramática mínima: el nombre y "[unk]" para todo lo demás. Así reconoce el nombre aunque se pronuncie distinto: en las pruebas, "Xia", "Sía", "Shía" y "Chía" dieron todas confianza 1.0.
4. **Doble verificación.** La gramática fuerza todo a "nombre o nada", así que el final de "fantasía" o "policía" también le suena a "xia". Cuando la gramática detecta el nombre, ese tramo de audio se vuelve a decodificar con el vocabulario completo. Si en ese momento se dijo una palabra que empezó claramente antes que el nombre, era el final de otra palabra y se descarta.

## Ajustes

En el panel → **Palabra de activación → Ajustar**:

- **Nombre**: cómo se llama el asistente; también es la palabra para despertarlo. Debajo se ve al instante si lo va a reconocer ("Va a responder cuando digas «Luna»").
- **Cómo suena (opcional)**: solo si no te reconoce, escribí el nombre como lo decís (por ejemplo "sia"). También acepta una frase corta ("oye xia").
- **Sensibilidad**: más alta acepta detecciones con menos confianza.

## Modo conversación

Activo por defecto (Ajustar → Conversación). Después de cada respuesta el asistente sigue escuchando para el próximo pedido, sin decir el nombre de nuevo: 15 segundos por defecto, de 4 a 60. Con 30 o más se le puede hablar de corrido, un pedido atrás del otro. Si no decís nada, vuelve en silencio a esperar el nombre. Cuando hace una pregunta ("¿Le mando…?") espera al menos 10 segundos.

Para cerrar antes: "gracias" (responde "De nada"), "chau", "listo", "nada más", "eso es todo". Tiene que ser la frase entera: "gracias, ahora poné una alarma" sigue siendo un pedido. Hay un tope de 40 turnos seguidos sin el nombre, por si la tele o una charla de fondo lo mantienen escuchando.

### Rápido y sin cortarte

- **Tono en vez de "Te escucho"**: al oír su nombre suena un tono corto y empieza a transcribir enseguida (decir "Te escucho" tardaba un segundo, y en ese segundo se perdía el principio del pedido). En los turnos siguientes suena un tono más suave. Si preferís la voz, está "Contestar «Te escucho»" en Ajustar → Conversación.
- **Pausas**: espera 2 segundos de silencio antes de dar el pedido por terminado (antes 1,5), así podés pensar o respirar a mitad de frase.
- **Nada se pierde**: si el reconocedor termina con "no entendí" (pasa con frases largas o ruido al final), usa lo último que había entendido mientras hablabas. Si el micrófono todavía no estaba libre, reintenta solo.
- Entre que termina de hablar y vuelve a escucharte pasan 0,25 s (antes 0,7).

## Frenarlo ("pará")

Mientras piensa, actúa en una app o habla, el asistente escucha (con otra instancia del mismo motor Vosk, sin internet):

- **"Pará", "basta", "frená", "cancelá", "callate", "silencio", "stop"**: frena lo que esté haciendo. Si estaba trabajando, corta el pedido al modelo y lo que estaba haciendo en la app, dice "Listo, paré" y vuelve a esperar el nombre. Si estaba hablando, se calla.
- **Su nombre**: lo interrumpe y escucha el pedido nuevo enseguida (como "Alexa" en medio de una respuesta).
- También se puede **tocar la píldora flotante** (✕), tocar la pantalla del asistente sobre el bloqueo, o el botón **Frenar** de la notificación. **Apagar** sigue apagando la escucha del todo.

El asistente **se entera** de que lo frenaron: en su memoria queda "me frenaste antes de terminar; ya había hecho: …", así "seguí" o "¿qué hiciste?" tienen sentido, y no retoma lo anterior solo. Lo que esperaba confirmación ("¿Le mando…?") se descarta.

"Para" es de las palabras más comunes del español y el teléfono se oye a sí mismo cuando habla, así que una palabra de frenar **solo cuenta dicha sola**: "¡pará!", "basta, basta", "pará ya", "Beto, pará"; no "para mí un café" ni la respuesta del asistente "para mandar mensajes necesito…". Para decidirlo, además de la gramática:

1. espera ~1,2 s de audio después de la palabra (la gramática avisa apenas termina la palabra, antes de saber si la frase sigue),
2. re-decodifica ese tramo con el vocabulario completo: tiene que oírse algo parecido a la palabra, y no una más larga que la contenga ("silenciosamente", "bastante"),
3. no puede haber voz pegada antes o después (por energía del audio y por palabras reconocidas), salvo el nombre o muletillas ("ya", "no", "che", "bueno", "por favor").

Prueba con el modelo real y voz sintetizada (2 voces × 2 velocidades, sensibilidad 0,3 / 0,5 / 0,8):

| Caso | Resultado |
|---|---|
| Palabras de frenar dichas solas o con muletillas (12 frases × 4) | 44 de 48 frenan; las que no, son la voz sintética lenta |
| Frases que no tienen que frenar: "para mí un café", "esto es para vos", "Para mandar mensajes necesito…", "Listo, cancelé la alarma", "Bastante bien", "Silenciosamente se fue", "Ya basta de lluvia esta semana"… (14 × 4) | 0 falsas en las tres sensibilidades |
| El nombre sigue funcionando igual con las palabras de frenar en la gramática | Xia 24/24 y Xiomara 12/12, mismas falsas alarmas que antes |

Mientras habla, el teléfono puede taparse a sí mismo: se activa el cancelador de eco si el equipo lo tiene, pero si "basta" no lo frena, decí su nombre (más tolerante) o tocá la píldora.

## Batería

Esperar el nombre tiene el micrófono abierto todo el tiempo, pero lo que más gasta es el reconocedor, no el micrófono. Desde la 0.11.0:

- **No reconoce en silencio.** `SpeechGate` mide el volumen de cada bloque de 100 ms contra el ruido de fondo, que aprende solo. Mientras no hay nada más fuerte que el fondo (×2, unos +6 dB), Vosk no trabaja. Cuando aparece sonido, le pasa también el segundo anterior (para no perder el comienzo del nombre) y sigue reconociendo hasta 1,2 s después de que vuelve el silencio. En una casa en silencio, el reconocedor queda apagado la mayor parte del día.
- **Con la tele o música de fondo, se pone exigente (0.19.0).** Si hay sonido casi todo el tiempo (unos 20 s seguidos), la compuerta estaría siempre abierta y Vosk trabajaría sin parar. Entonces, además de superar el fondo, un bloque tiene que ser ~1,6 veces más fuerte que el promedio de los últimos segundos: la voz de quien le habla al teléfono (más cerca) pasa; la tele del otro lado del cuarto, no. Cuando el lugar se calma vuelve sola a lo normal (en pocos segundos ya atiende cualquier voz). Queda anotado en el registro ("ESCUCHA hay sonido de fondo todo el tiempo…") y "Copiar diagnóstico" dice qué parte del tiempo trabajó el reconocedor.
- **Pausa con la pantalla apagada si conviene** (Ajustar → Batería): con la pantalla apagada y sin cargar, se pausa si la batería está baja (15 % o menos) o en modo ahorro. También se puede elegir no escuchar nunca con la pantalla apagada. Al prender la pantalla o enchufar el cargador vuelve solo; con la pantalla prendida o cargando escucha siempre. El estado lo dice ("En pausa por batería baja…").

Pruebas con el modelo real, voz sintetizada y ruido de fondo agregado (3 semillas de ruido), con y sin la compuerta:

| Ruido de fondo | Nombre detectado | Falsas alarmas (de 42) | Flujo de 70 s (9 nombres) |
|---|---|---|---|
| Sin ruido | 24/24 igual | 5 con compuerta, 4 sin | 9/9 igual |
| Moderado (RMS 150) | 24/24 igual | 3–4 con compuerta, 6–7 sin | 9/9 igual |
| Fuerte (RMS 400) | 24/24 igual | 7–8 con compuerta, 6–7 sin | 0–3 activaciones de más con compuerta, 2–5 sin |

Es decir: detecta igual y, con ruido moderado, se activa sola menos que antes. "Pará" sin ruido se reconoce igual que sin la compuerta.

## Resultados de las pruebas

Se probó el mismo código Kotlin de la app (`WakePhraseDetector`) con el modelo real y voz sintetizada (espeak-ng) a tres velocidades:

| Caso | Resultado |
|---|---|
| "Xia", "Sía", "Shía", "Chía", "oye Xia", "Xia, qué hora es", "hola Xia", "che Xia" | 24 de 24 detectadas |
| Frases difíciles con "-sía" / "-cía" (fantasía, cortesía, policía, vacía, Lucía, Asia, hacía…) y frases comunes | 4 de 42 activaciones falsas |
| Flujo continuo de 70 s con 9 nombres entre 21 frases | 9 de 9, en el momento correcto |
| Nombre partido en dos palabras ("Xiomara" → "sio mara"): 4 formas de decirlo × 3 velocidades | 12 de 12 detectadas; 3 de 15 falsas, todas con "sí, mañana" |

La voz sintetizada no reemplaza una prueba con voces reales y ruido de ambiente; los números sirven para comparar cambios, no como precisión final. Si se activa sola con frecuencia, conviene un nombre más distintivo, de dos o tres sílabas.

## Incluir el modelo dentro del APK (opcional)

Por defecto el modelo no viaja en el APK (queda en ~25-45 MB según arquitecturas). Para un APK que funcione sin internet desde el primer uso:

```bash
./gradlew assembleDebug -Pcontrolxia.bundleVoskModel=true
```

Gradle descarga el zip una vez y lo cachea en `.gradle/vosk/` (o copialo ahí a mano). Para un APK más liviano se pueden limitar las arquitecturas: `-Pcontrolxia.abis=arm64-v8a` (así se arma el APK que se manda al teléfono desde la 0.6.0).
