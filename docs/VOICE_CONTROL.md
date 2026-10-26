# Manejar el teléfono solo con la voz

Objetivo: que todo el teléfono se pueda usar sin tocarlo. La referencia es el **Acceso por voz** de Google (Voice Access); encima de eso, el agente con LLM resuelve los pedidos complejos.

## Varias cosas en un solo pedido (sin el modelo)

"Necesito que entres en Mercado Libre, busques zapatillas, filtres de menor a mayor precio, saques captura de los primeros 4 y lo guardes en un archivo de notas" lo hace la app sola, paso a paso (ver [AGENT.md](AGENT.md)). Más ejemplos:

| Decí | Hace |
|---|---|
| "abrí mercado libre, buscá auriculares, ordená de menor a mayor y sacá captura de los primeros 5" | Busca, ordena, saca las capturas que hagan falta (baja si no entran) y anota los 5 productos |
| "…y guardalo en una nota" | Guarda la búsqueda, los productos con su precio y dónde quedaron las capturas en `Documentos/ControlXIA` |
| "abrí el chat de Juan, escribile que llego tarde y mandalo" | Abre el chat, escribe y pregunta antes de mandar |
| "entrá al chat de Rebeca y mandale un audio que diga feliz cumpleaños" | Arma el audio y pregunta antes de mandar |
| "poné una alarma a las 7, subí el volumen y abrí Spotify" | Las tres cosas, en orden |

Las capturas las saca el control de apps (Android 11 o más nuevo) y quedan en `Imágenes/ControlXIA`. Si después de actualizar no saca capturas, apagá y volvé a prender el control de apps en Accesibilidad.

## Sin el modelo (sin créditos ni cupo)

Casi todo lo cotidiano anda **sin LLM**, y cuando hace falta el modelo el asistente pasa solo por los gratis antes de rendirse:

1. **Comandos directos** (tabla de abajo) y **habilidades locales** (`brain/LocalSkills`): reglas en español rioplatense, como Dicio. No gastan cupo.
2. **Cadena de modelos**: si el modelo elegido se queda sin cupo ("tokens per day", créditos, o un límite que pide esperar más de 30 s), sigue solo con el siguiente: los otros modelos gratis del mismo proveedor (en Groq y Gemini **cada modelo tiene su propio cupo diario**: gpt-oss-120b → qwen3.8-27b → gpt-oss-20b) y después los otros proveedores con clave cargada. Los que se quedaron sin cupo se saltean hasta que se renuevan (`brain/QuotaTracker`). Si se termina a mitad de un pedido, el siguiente sigue desde lo ya hecho.
3. Si no queda ningún modelo, lo dice y recuerda qué se puede pedir igual.

Un pedido con varias partes ("buscá zapatillas y mandale el link a Juan") lo resuelve el modelo si hay; sin modelo, las reglas hacen lo que pueden.

| Habilidad local | Ejemplos |
|---|---|
| Mensajes | "mandale a Juan que llego tarde", "decile a mi pareja que la quiero", "mandale un sms a mamá que ya salgo", "mandale al grupo fútbol 2 que hoy no voy", "preguntale a Juan si viene a cenar" |
| Otras apps de chat | "mandale a Juan por Telegram que llego tarde", "mandale a Juan que llego tarde por Telegram", "decile a Ana por Instagram que ya voy" (también Messenger y Signal) |
| Audios | "mandale un audio a Rebeca", "mandale un audio a Juan que diga feliz cumpleaños" |
| Leer y responder | "leeme los mensajes", "leeme los mensajes de Juan", "¿tengo mensajes?", "respondele que sí", "contestale a Juan que en 10 llego" |
| Notificaciones | "leeme las notificaciones", "leeme las notificaciones de WhatsApp", "¿qué notificaciones tengo?", "¿tengo alguna notificación del banco?", "abrí la notificación de Gmail", "borrá las notificaciones" |
| Alarmas y temporizadores | "poneme una alarma a las 7 y media de la tarde", "despertame mañana a las 6 y cuarto", "temporizador de 5 minutos", "avisame en media hora", "apagá la alarma", "posponela", "¿a qué hora suena mi alarma?" |
| Calendario | "agendá dentista el jueves a las 4 de la tarde", "recordame comprar pan mañana a las 10", "anotá reunión con Juan el 25 de octubre a las 9" |
| Cuentas | "cuánto es 25 por 4", "el 15 por ciento de 2000", "raíz de 81", "7 al cuadrado" |
| Buscar | "buscá zapatillas nike más baratas en Mercado Libre", "buscá en YouTube recetas de pizza", "poné música de Queen en Spotify", "buscá el clima" |
| Cualquier app | "buscá pizza en PedidosYa", "buscá vuelos a Bariloche en Despegar" (abre la app, toca su lupa, escribe y busca; si no hay una app con ese nombre, busca en Google), "en Spotify tocá Biblioteca", "abrí YouTube y andá a Suscripciones" |
| Secciones y chats | "abrí los reels", "mostrame mis compras", "llevame a casa", "abrí el chat de Juan", "abrí el grupo fútbol 2" |
| Otros | "¿qué hora es?", "¿qué día es hoy?", "mi pareja es Lucía", "repetí" |

Si el reconocimiento de voz entiende mal el nombre ("che Beto" → "chevetó"), se reconoce por cómo suena y responde "¿Sí? ¿Qué necesitás?" en vez de mandárselo al modelo.

## Cómo está armado

Hay dos caminos, y el asistente elige solo:

1. **Comandos directos** (`brain/DirectCommands` + `DirectCommandRunner`): frases cortas y fijas ("atrás", "bajá", "tocá 5", "subí el volumen", "sacá una foto"). Se resuelven en el teléfono, **sin el modelo**: son al instante, no gastan tokens y andan aunque se termine el cupo gratis de Groq. Los que se ven en pantalla no se dicen en voz alta: aparece un texto corto, una vibración, y sigue escuchando el próximo comando (en modo conversación, sin repetir el nombre).
2. **El agente** (LLM con herramientas): todo lo demás ("buscá zapatillas en Mercado Libre y mandale el link a Juan"). Tiene las mismas capacidades como herramientas (`phone`, `camera`, `call`, `send_audio`…).

Solo entra como comando directo la **frase entera**: "subí el volumen" sí, "subí el volumen y mandale a Juan…" va al modelo. Si un comando directo no se puede resolver acá (no hay una app con ese nombre, el botón no está en pantalla, el contacto es ambiguo), también pasa al modelo.

## Comandos directos

| Qué | Cómo decirlo (ejemplos) |
|---|---|
| Sistema | "atrás", "inicio", "apps recientes", "bajá las notificaciones", "ajustes rápidos", "bloqueá el teléfono", "sacá una captura", "menú de apagado", "pantalla dividida" |
| Desplazar | "bajá", "subí", "seguí bajando", "deslizá a la izquierda / derecha" |
| Tocar cualquier cosa | "mostrá los números" → aparece un número sobre cada cosa tocable → "tocá 5" (o solo "5"), "mantené apretado 5", "ocultá los números". También "tocá Guardar", "tocá el botón de enviar" |
| Escribir | Con un campo abierto: "escribí hola, ¿cómo estás?", "borrá todo", "enter" |
| Volumen | "subí / bajá el volumen", "subí el volumen un poco / bastante", "volumen al máximo / a la mitad / al 30", "silenciá", "activá el sonido" |
| Música y videos | "pausa", "pará el video", "dale play", "siguiente canción", "canción anterior" |
| Linterna | "prendé / apagá la linterna", "linterna" |
| Conexiones | "activá / apagá el wifi", "prendé el bluetooth", "activá el modo avión", "apagá los datos" |
| Brillo | "subí / bajá el brillo", "brillo al máximo / al 40" |
| Apps | "abrí Instagram", "entrá a YouTube" |
| Cámara | "abrí la cámara", "cámara frontal", "sacá una foto", "sacame una selfie", "empezá a grabar", "terminá el video", "cambiá de cámara" |
| Llamadas | "llamá a mamá", "llamá al 11 5555 4444", "atendé", "colgá", "rechazá la llamada" |
| Ajustes rápidos | Cualquier botón por su nombre: "activá no molestar", "desactivá la rotación automática", "activá el ahorro de batería", "activá la zona wi-fi". Mira si ya estaba como se pidió antes de tocarlo |
| Ajustes | "abrí los ajustes de batería / wifi / sonido / pantalla / ubicación / almacenamiento / seguridad / aplicaciones…", "configuración" |
| Batería | "¿cuánta batería me queda?" |
| Editar texto | "copiá todo", "pegá", "cortá el texto", "seleccioná todo" |
| Apps | "volvé a la app anterior", "apagá la pantalla" (bloquea) |
| Frenarlo | "pará", "basta", "cancelá" (ver [WAKE_WORD.md](WAKE_WORD.md#frenarlo-pará)) |
| Ayuda | "¿qué puedo decir?" |

Se toleran el nombre del asistente adelante ("Beto, atrás"), "che", "dale", "por favor", y números dichos en palabras ("tocá el veinticinco").

### Cómo funcionan por dentro

- **Botones del sistema** (atrás, inicio, notificaciones, bloquear, captura): acciones globales del servicio de accesibilidad.
- **Wi-Fi, Bluetooth, modo avión, datos**: desde Android 10 las apps no pueden prenderlos por código. Se abre el panel del sistema y el control de apps toca el interruptor si no está como se pidió.
- **Brillo**: se abren los ajustes rápidos y se mueve la barra con el control de apps (no hace falta el permiso especial de "modificar ajustes").
- **Música y videos**: las mismas teclas que unos auriculares (play, pausa, siguiente); le llegan a la app que esté reproduciendo.
- **Números en pantalla**: una ventana del servicio de accesibilidad dibuja los números (no necesita permisos extra, no se puede tocar) y se actualizan cuando cambia la pantalla.

## Con el teléfono bloqueado

Android no deja que ninguna app maneje la pantalla de otras sobre el bloqueo (tampoco el asistente de Google). Así que, cuando un pedido necesita la pantalla —mandar un WhatsApp, abrir una app, buscar en una app, cambiar un ajuste— el asistente **pide desbloquear** ("Desbloqueá el teléfono para mandarlo por WhatsApp"): aparece la huella o el PIN, un toque, y **sigue solo con el pedido**, pasando de la pantalla sobre el bloqueo a la burbuja flotante. Si no se desbloquea en 30 segundos, lo deja ahí.

Anda **sin desbloquear**: atender o cortar llamadas, alarmas, temporizadores, calendario, la hora, cuentas, sacar una foto (cámara segura), volumen, música y linterna.

**Lo privado** —leer mensajes y notificaciones, responder, mandar SMS o audios, llamar— depende de Ajustar → Privacidad → "Mensajes y llamadas con el teléfono bloqueado", porque cualquiera que diga el nombre cerca de tu teléfono podría pedirlo:

| Opción | Qué hace |
|---|---|
| No | Bloqueado no lo hace: hay que desbloquear y volver a pedirlo |
| **Huella** (por defecto) | Pide la huella (o cara o PIN) y sigue solo |
| Mi voz | Pide decir tu **contraseña**: comprueba que dijiste la contraseña y que es tu voz. Si no te reconoce en dos intentos, pide la huella. Después de reconocerte no vuelve a pedirlo por 2 minutos |
| Siempre | Lo hace sin desbloquear, como antes |

**Mi voz**: elegís una contraseña de 2 a 4 palabras comunes y la decís 3 veces para que aprenda tu voz (baja una vez un modelo de 13 MB de Vosk que saca la "huella" de la voz; todo queda cifrado en el teléfono). El nivel de parecido que pide se ajusta a cuánto se parecen entre sí tus grabaciones. Con **Probar** ves cuánto se pareció ("parecido 78 %, pide 62 %"). Es más cómodo que la huella pero menos seguro: una grabación buena de tu voz diciendo la contraseña podría pasar, así que no la digas delante de otros.

"Mostrar contenido bloqueado" solo oculta el texto en la pantalla; la voz igual lo dice.

Para abrir la pantalla de desbloqueo desde segundo plano hace falta el permiso **Mostrar sobre otras apps** (el mismo que ya usa para abrir apps).

## Notificaciones

"Leeme las notificaciones" lee las que están en la barra en este momento, agrupadas por app y de la más nueva a la más vieja ("Tenés 4 notificaciones. WhatsApp: Juan, hola; Fútbol 2, Pedro, hoy a las 9. Gmail: Banco, tu resumen está disponible."). Lee hasta 8 y dice cuántas más hay; saltea las fijas (música sonando, descargas, servicios) y los resúmenes de grupo. Se puede filtrar por app o por quién ("las de WhatsApp", "alguna del banco"), abrir la más nueva ("abrí la notificación de Gmail", como si la tocaras) o borrarlas. Usa el mismo acceso a notificaciones que leer mensajes, no guarda nada y anda bloqueado.

## Cámara

Usa la app de cámara del teléfono, así las fotos y videos quedan en la galería como siempre. El botón de disparo se busca por su nombre o id ("obturador", "shutter", "grabar") y por estar abajo al centro; si la app no lo nombra, se toca ese lugar. Con el teléfono bloqueado, "sacá una foto" abre la cámara sobre el bloqueo.

**Terminar un video por voz.** Mientras otra app graba, Android le da silencio al micrófono de las demás, salvo a un servicio de accesibilidad que tenga una ventana a la vista: según la documentación de Android, *"esto permite controlar una llamada o una grabación de video con comandos de voz"*. Por eso, mientras se graba aparece el aviso rojo "● Grabando" (del servicio de accesibilidad) y el motor de voz escucha, sin internet, "terminá el video" (también "pará de grabar", "cortá el video"…). El reconocedor de Google no recibe audio durante la grabación, así que el nombre solo no alcanza: hay que decir la frase. Tocar el aviso también termina el video.

## Audios de WhatsApp

- "Mandale un audio a Juan": dice "Hablá después del tono", suena un tono, graba hasta que te quedás callado ~2 segundos (o 2 minutos como máximo), y pregunta "¿Le mando a Juan el audio de 6 segundos?".
- "Mandale un audio a Juan que diga feliz cumpleaños": el audio lo dice la voz del asistente.
- Con el "sí", se pasa a WhatsApp: directo al chat si el contacto tiene número, o eligiendo el chat por nombre en la pantalla "Enviar a…" (grupos), y se toca enviar.

Se graba con el micrófono propio (no apretando el botón de WhatsApp) porque mientras WhatsApp graba, el asistente no puede oír cuándo terminaste. Desde la 0.15.0 el audio se guarda como **M4A (AAC)**, lo que reproduce cualquier teléfono: antes era OGG/Opus y en algunos llegaba mudo. Antes de mandarlo se sube el volumen si quedó bajo, se comprueba que el archivo se pueda reproducir (si no, va como WAV) y, si quedó en silencio, no se manda y lo dice.

## Corregir el mensaje antes del "sí"

Cuando pregunta "¿Le mando a Rodri: «…los escribió la guía»?" y entendió mal una palabra, no hace falta dictarlo todo de nuevo:

| Decí | Queda |
|---|---|
| "cambiá guía por IA", "reemplazá guía por IA", "en vez de guía poné IA", "no es guía, es IA" | Cambia esa palabra y vuelve a preguntar |
| "no, ponele …", "no, que diga …", "mejor decile …" | El mensaje entero nuevo, al mismo contacto |
| "agregale un abrazo" | Lo suma al final |
| "sacale muy" | Lo saca |

Si la palabra no está, lo dice y repite la pregunta. "No, decile a Juan…" es otro pedido (otro contacto).

**Respuestas más rápidas.** Cuando espera un sí o un no, un "sí" claro ("sí", "dale", "mandalo") se toma apenas lo decís, sin esperar el silencio; un "no" espera un segundo por si sigue ("no, ponele…"). El tono suave suena cuando el micrófono ya está escuchando (antes sonaba antes y se podía perder la primera palabra). En Android 13+ el reconocedor prefiere las palabras del mensaje, el nombre del contacto, "IA" y apps comunes.

## Alarmas y temporizadores

"Poné una alarma a las 7", "despertame mañana a las 6 y cuarto", "temporizador de 10 minutos". Primero se le pasan a la **app de Reloj** (así aparecen ahí); para saber si la tomó, se mira la próxima alarma del sistema, que el Reloj actualiza. Si el Reloj no la toma (no hay, la rechaza, el teléfono está bloqueado o falta el permiso de mostrar sobre otras apps), **la pone ControlXIA**: alarma exacta con el mismo mecanismo que el Reloj (ícono en la barra, suena aunque el teléfono duerma o se reinicie), con el sonido de alarma del sistema y una pantalla sobre el bloqueo con **Detener** y **Posponer**.

Antes no andaba porque faltaba el permiso que exige la app de Reloj para crear alarmas desde otra app (`SET_ALARM`) y no había plan B.

| Decí | Hace |
|---|---|
| "apagá la alarma", "pará la alarma" | La apaga (la propia o la del Reloj) |
| "posponela", "cinco minutos más" | La pospone 10 minutos |
| "¿a qué hora suena mi alarma?", "¿qué alarmas tengo?" | Dice la próxima (del Reloj o propia) |
| "cancelá las alarmas" | Cancela las que puso ControlXIA (las del Reloj se borran en el Reloj) |

Mientras suena una alarma propia, el motor de voz oye "apagá la alarma" o "posponela" **sin decir el nombre** y sin internet. Si nadie la apaga, **se apaga sola a los 10 minutos**. Si la notificación no puede sonar (sin permiso de notificaciones o con el canal "Alarmas" silenciado), el sonido lo pone la app.

## Gestos con las manos

Hay dos formas, las dos en Ajustar → **Gestos con las manos**.

### Saludar al teléfono (sin cámara)

Pasando la mano por encima de la pantalla, a unos centímetros y sin tocarla. Usa el **sensor de proximidad** (el que apaga la pantalla cuando te acercás el teléfono a la oreja), así que anda **con la pantalla apagada** y casi no gasta batería. Viene activado.

| Gesto | Hace |
|---|---|
| 👋 Un saludo con la pantalla apagada | Prende la pantalla (queda la pantalla de bloqueo; con desbloqueo facial, el teléfono puede desbloquearse solo) |
| 👋👋 Dos saludos seguidos | Te escucha, como si dijeras el nombre (con la pantalla apagada, también la prende) |
| ✋ Tapar un segundo | Si suena una alarma, la pospone; si el asistente está hablando o trabajando, lo frena; si estás mirando un video, lo pausa |
| ✋↑ Tapar uno o dos segundos y soltar (bloqueado o con la pantalla apagada) | Pausa la música; si la había pausado un gesto (en los últimos 10 min), la sigue. Desde la 0.19.0 |

- **Un saludo** es que el sensor quede tapado un instante (hasta 0,8 s) y se destape. Para que el bolsillo o el teléfono boca abajo no cuenten, antes tiene que haber estado destapado al menos 0,6 s. Si igual la prende y enseguida queda tapada (estaba en el bolsillo), la vuelve a apagar.
- **Tapar y soltar** cuenta al soltar (entre 1 y 2,5 s tapado), así que anda aunque el teléfono esté dormido, en la mesa o en la mano, y **no en el bolsillo** (ahí no se suelta). Además pide que antes haya estado destapado al menos 2 s: la tela del bolsillo destapa solo de a ratitos. Si el "tapar" ya hizo algo (posponer la alarma, frenar al asistente), al soltar no hace nada más. Desbloqueado y con la pantalla prendida no lo hace (están las señas con la cámara y la mano que usa el teléfono tapa el sensor sin querer). Lo pausado con ✋↑ se puede seguir con ✊ frente a la cámara y al revés.
- Durante una llamada no hace nada: ahí el sensor es para la oreja.
- Necesita la escucha de ControlXIA encendida. Con la pantalla apagada y la batería baja o en ahorro (si está activado "Pausar con batería baja"), se pausa igual que la escucha.
- En los ajustes hay un **probador**: mientras están abiertos, dice en vivo si el sensor ve tu mano y si contó un saludo.
- Algunos teléfonos (varios Xiaomi, por ejemplo) no tienen un sensor real sino uno "virtual" que solo funciona en llamadas o con la pantalla prendida: ahí el saludo con la pantalla apagada puede no andar.

### Señas frente a la cámara (mirando videos)

Ajustar → Gestos con las manos → **Señas con la cámara**. Mientras mirás videos o reels (o con cualquier app, si activás **Con cualquier app**, que gasta bastante más batería), la cámara frontal mira tus manos. Ajustes muestra en vivo si está mirando, por qué, y la última seña que vio.

**Señas con el dedo y el puño (desde la 0.18.0)**: **☝️ índice para arriba** medio segundo es el reel, Short o TikTok siguiente; **👇 para abajo**, el anterior; **👉 / 👈 al costado**, la foto o historia siguiente o anterior. La app hace **el mismo deslizamiento que harías con el dedo en la pantalla**, así que anda en Instagram, TikTok, YouTube Shorts y cualquier app. Cada seña cuenta **una sola vez**: hay que relajar la mano (o bajarla) antes de la próxima, hay un segundo como mínimo entre una y otra, y el sentido contrario no cuenta por 2 s (al soltar el dedo después de apuntar arriba, a veces se ve "abajo"). El **✊ puño** pausa o sigue el video. La palma abierta ya no hace nada sola: se confundía con la mano que usa el teléfono. Cada seña reconocida muestra un cartelito ("⬆️ siguiente").

**Videos en WhatsApp con un gesto (desde la 0.16.0).** Con un chat de WhatsApp abierto, el **puño ✊ sostenido** casi un segundo empieza a grabar un video con la cámara de adelante (la misma que mira las señas, así que se puede terminar con otro gesto). Para terminar: bajá la mano y hacé ✊ otra vez (como mucho dura un minuto). Después pregunta "¿Le mando a «Rodri» el video de 12 segundos?" y lo contestás con la voz, 👍 o un guiño; con el "sí" lo pasa a ese chat y toca enviar. Mientras graba, la escucha del nombre se pausa para que el micrófono sea del video. Si la escucha está apagada, alcanza con 👍 (o 👎 para descartarlo). Se apaga en Ajustar → Gestos → "Videos en WhatsApp con un gesto".

Con el teléfono **bloqueado y música sonando**, el índice a los costados cambia de tema, arriba/abajo sube o baja el volumen y el puño pausa o sigue. Desde la 0.19.0:

- Después de pausar con ✊ la cámara **sigue mirando 45 s**, así otro ✊ la sigue (antes se apagaba enseguida porque ya no sonaba nada). Pasado ese rato, con la pantalla apagada, sirve **tapar y soltar** el sensor.
- Cada seña **deja la pantalla prendida unos segundos más**, para hacer otra (cambiar dos temas seguidos, subir el volumen varias veces).
- Al prenderse la pantalla bloqueada, la cámara **espera 3 s**: el desbloqueo con la cara usa la cámara frontal. Si igual se la saca el sistema, queda anotado en el diagnóstico.
- Bloqueado solo cuentan como "estás usando el teléfono" los toques (el PIN, una notificación): la pantalla de bloqueo cambia textos y se desplaza sola y eso no tiene que frenar las señas.

Bloqueado y sin música la cámara no mira: el desbloqueo con la cara también usa la cámara frontal.

**Batería**: sin manos a la vista la cámara analiza 3 cuadros por segundo; después de 20 s sin manos, 2, y le pide a la cámara que saque menos cuadros (si la cámara del teléfono lo permite; el diagnóstico dice cuántos usa). Apenas aparece una mano vuelve a 10.

**Probar con la cámara** abre la cámara como un espejo y muestra dónde ve tu mano (círculo verde cuando la mano cuenta: entera y a buena distancia), qué seña entiende y cada deslizamiento. **Copiar diagnóstico** copia un resumen (qué está activado, si el control de apps está conectado, el sensor, lo último que pasó) para pegarlo en un chat.

**Contestar sí o no con un gesto**: cuando el asistente pregunta algo ("¿Le mando a Juan…?"), la cámara mira tu cara y tus manos un momento (hasta un minuto): **guiñar un ojo o asentir** es "sí", **negar con la cabeza** es "no", y también 👍 / 👎. Un parpadeo no cuenta como guiño. Usa el modelo de la cara de MediaPipe (3,7 MB, se baja con el de gestos).


| Seña | Hace |
|---|---|
| ☝️ Índice para arriba, medio segundo | Reel, Short o TikTok siguiente |
| 👇 Índice para abajo | El anterior |
| 👉 👈 Índice al costado | Foto o historia siguiente o anterior |
| ✊ Puño casi un segundo | Pausa o sigue el video (sin video ni música, nada) |
| ✊ Puño, en un chat de WhatsApp | Graba un video para ese chat (✊ otra vez para terminar) |
| 👍 Pulgar arriba | Me gusta (dos toques en el medio) |
| ✌️ V | Pausa y te escucha, sin decir el nombre |
| 🙌 Las dos manos arriba | Pausa y pregunta "¿Qué necesitás?" |

- Usa el **reconocedor de gestos de MediaPipe** (Google, Apache 2.0) y los 21 puntos de la mano: el dedo apuntando se calcula con la forma de la mano (índice bien estirado, los otros tres doblados, y casi vertical u horizontal: en diagonal no cuenta); el puño, también por la forma cuando MediaPipe no lo nombra. La lógica está en `AirGestures` y `HandSigns`, sin Android y con pruebas.
- Para que no se dispare sin querer:
  - Solo cuenta una mano **entera en la imagen y a buena distancia** (ni cortada en el borde, ni pegada a la pantalla como la que usa el teléfono, ni lejos como alguien atrás).
  - **Mientras usás el teléfono** (tocás, escribís o deslizás) y 2,5 s después, no se miran señas.
  - 👍 y ✌️ piden que MediaPipe esté **seguro**; el dedo, medio segundo quieto en la misma dirección.
  - Fuera de una app de videos, el puño **pausa solo si algo suena** y "sigue" solo si lo pausó un gesto en los últimos 10 minutos: nunca arranca música sola. 👍 es "me gusta" solo en apps de videos.
  - Hay ~1 s entre acciones y, para repetir una seña, hay que relajar o bajar la mano. Vibra apenas al actuar.
  - Si algo igual se activa solo, el registro de "Copiar diagnóstico" dice qué vio y qué hizo (o por qué no hizo nada).
- La cámara se prende **solo mientras algo se reproduce o hay una app de videos adelante** (Instagram, TikTok, YouTube, Facebook, Netflix, Snapchat) y se apaga a los 8 s. Analiza ~5 cuadros por segundo en el teléfono: no se guardan ni se mandan imágenes.
- Las señas que tocan la pantalla necesitan el **control de apps** (accesibilidad).
- El modelo (8 MB) se baja la primera vez que se activa. Android solo deja usar la cámara en segundo plano si el servicio arrancó con la app a la vista: se activa desde la app y al abrirla se reactiva si quedó apagado.

## Casa: teles y compus

Ajustar → **Casa**: «Buscar teles» encuentra las teles Android y Google TV del wifi; «Vincular» hace que la tele muestre un código de 6 caracteres y lo escribís una vez (es el mismo protocolo que la app de control remoto de Google, con certificado propio y la huella de la tele guardada: si otro aparato se hace pasar por la tele, no se le habla). Las compus con Windows necesitan un programita ([pc/README.md](../pc/README.md)), que se instala con un comando y muestra un código para vincularlas.

| Decí | Hace |
|---|---|
| "prendé la tele", "apagá la tele del living" | Prende o apaga (si ya estaba, lo dice) |
| "subile 5 a la tele", "bajá el volumen de la tele", "silenciá la tele" | Volumen |
| "poné pausa en la tele", "seguí", "siguiente" | Lo que se está viendo |
| "poné Netflix en la tele", "prendé la tele y poné YouTube" | Abre la app (Netflix, YouTube, Disney+, Prime Video, Max, Spotify, Paramount+, Apple TV, Crunchyroll, Plex, Twitch) |
| "prendé la compu de escritorio" | Wake-on-LAN (mejor por cable) |
| "apagá la compu", "reiniciá la compu" | Pregunta antes |
| "suspendé la compu", "bloqueá la compu", "subí el volumen de la compu" | Directo |
| "abrí YouTube en la compu", "abrí lanacion punto com en la compu" | Abre la página (o la busca en Google) |

Solo cuenta si nombrás una tele o una compu (o una vinculada por su nombre, "la del living"): "subí el volumen" a secas sigue siendo del teléfono. Con varias teles o compus y sin decir cuál, pregunta "¿Cuál tele: «Living» o «Pieza»?". Si el router le da otra dirección, la vuelve a buscar sola. Todo pasa dentro de tu red.

## Llamadas

"Llamá a mamá" llama directo si hay un solo contacto con ese nombre o apodo (si hay dudas, el modelo pregunta cuál). Cuando lo pide el modelo, se confirma antes ("¿Llamo a Lucía?"). "Atendé" y "colgá" usan el permiso de administrar llamadas; se piden junto con contactos y SMS en el panel.

## Qué miramos en GitHub

Búsqueda de octubre de 2026 (las estrellas son las que mostraba GitHub):

| Proyecto | Qué tomamos |
|---|---|
| [Acceso por voz de Google](https://support.google.com/accessibility/android/answer/6151854?hl=es-419) (no es open source) | La lista de comandos: botones del sistema, "mostrar números" + "tocar N", desplazar, volumen, Wi-Fi/Bluetooth, escribir. Es la vara de "manejar el teléfono 100 % con la voz" |
| [DicioTeam/dicio-android](https://github.com/DicioTeam/dicio-android) (1,5k ★, GPL-3.0) | Asistente Android open source, también con Vosk. Habilidades simples sin nube: linterna, multimedia, llamadas, temporizador |
| [droidrun/mobilerun](https://github.com/droidrun/mobilerun) y su Portal | Agente LLM que maneja Android con el árbol de accesibilidad; el Portal dibuja los elementos numerados en pantalla |
| [sannabotdev/sannabotapp](https://github.com/sannabotdev/sannabotapp) (MIT) | Asistente de voz Android con agente: mensajes, llamadas, notificaciones, automatización de apps |
| [Ayush0Chaudhary/blurr](https://github.com/Ayush0Chaudhary/blurr) (990 ★) | Agente que usa Android "como una persona" con accesibilidad, palabra de activación y disparadores |
| [yashab-cyber/opendroid](https://github.com/yashab-cyber/opendroid) | Agente autónomo con LLM local o remoto y control de pantalla por accesibilidad |

Lo que más rinde para "100 % voz" no es otro agente sino **comandos directos sin LLM** (como el Acceso por voz), con el agente para lo complejo. Eso es lo que se implementó.

## Límites conocidos

- Todo esto se probó con pruebas automáticas (comandos directos: 148 frases; habilidades locales: 81; lectura de notificaciones: 10 casos; señas de la mano: 20 casos; el bucle del agente con un modelo simulado), **no en un teléfono real**. Buscar en cualquier app, tocar por nombre y mandar por Telegram, Messenger, Instagram o Signal se guían por lo que cada app anuncia a la accesibilidad ("Buscar", "Enviar"): en apps que dibujan todo a mano puede no encontrar la lupa; en ese caso lo dice y queda "mostrá los números". Las partes que tocan otras apps (botón de la cámara, interruptores de Wi-Fi, "Enviar a…" de WhatsApp) dependen de cómo dibuja cada fabricante su pantalla: si algo falla, el **Registro del agente** dice en qué paso.
- "Terminá el video" depende de que el teléfono respete la regla de audio compartido para accesibilidad.
- Atender y cortar llamadas por voz: con el teléfono sonando el micrófono está libre; en plena llamada, el audio lo tiene la llamada.
- El APK para el teléfono se arma solo para arm64 (casi todos los teléfonos de los últimos años): con MediaPipe para las dos arquitecturas superaba el tamaño que se puede mandar por chat. Para otros equipos: `./gradlew assembleDebug -Pcontrolxia.abis=arm64-v8a,armeabi-v7a`.
