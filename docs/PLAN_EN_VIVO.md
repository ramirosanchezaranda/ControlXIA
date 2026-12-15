# Plan: «Beto en vivo» (lo mejor de Skydive, en el teléfono)

Plan para sumar a ControlXIA lo que mostró OpenAI con **Skydive**: manejar el teléfono hablando, rápido, viendo qué hace y corrigiéndolo sobre la marcha, y que además **te enseñe** señalando en la pantalla. Escrito el 15/12/2026 para que lo implemente **Claude Sonnet**, una fase por versión.

> **Para Claude Sonnet, antes de empezar:** leé `CLAUDE.md` y `docs/PRD.md` (producto, preferencias del usuario, cómo se compila y entrega). Este plan no reemplaza al PRD: lo continúa. Hacé **una fase por versión** (0.20.0, 0.21.0…), en orden, y al terminar cada una seguí la entrega del PRD §2 (subir versión, pruebas + lint + APK, commit, push, zip, respuesta en español) y actualizá el PRD (estado, historial, pendientes) y la casilla de esta fase en §12. No hay teléfono en el entorno: todo lo que decide va **sin Android y con pruebas**; lo de Android se deja simple y con registro en `AgentLog` para diagnosticar con "Copiar diagnóstico". Si algo del plan choca con el código real, gana el código: adaptá y anotalo en §12.

---

## 1. Qué es Skydive (lo que se sabe al 15/12/2026)

Fuentes: [openai.com/index/meet-skydive](https://openai.com/index/meet-skydive/), [documentación](https://learn.chatgpt.com/docs/features/skydive), [The Verge](https://www.theverge.com/ai-artificial-intelligence/1055846/openai-skydive-chatgpt-computer-use), [VentureBeat](https://venturebeat.com/orchestration/openai-unveils-skydive-a-persistent-audio-visual-agent-that-controls-your-entire-computer-by-voice-in-near-realtime), Bloomberg, y los dos videos que mandó el usuario.

- Lanzado el **14/12/2026** en la app de ChatGPT para **macOS** (Windows "pronto"). Solo Pro (USD 100–500/mes) y Business Premium; **no** en la UE, Reino Unido ni Suiza todavía. Gasta del cupo: con Pro 100, unas 5 h por semana.
- **Cómo es tan rápido:** en vez de "captura → modelo → clic → otra captura", le manda al modelo **video en vivo del escritorio** y **tu voz como audio**, a la vez. Empieza a actuar **mientras todavía estás hablando**. Responde a lo que ve **17× más rápido** (26× en "Fastest") que el uso de computadora anterior; las tareas completas (OSWorld 2.1) terminan **~5× más rápido** (2 min contra 11), porque muchas veces lo que se espera es a que la app cargue.
- **Dibuja sobre la pantalla:** textos, flechas, círculos y anotaciones en una capa encima de todo. Puede **enseñarte**: "¿cómo hago una máscara de capa?" → te circula dónde tocar. También responde con texto en pantalla (más rápido que la voz) y le podés pedir otro color.
- **Siempre manda el usuario:** si movés el mouse o escribís, toma el control vos y Skydive sigue cuando parás. Botón **Detener** en pantalla o **Esc dos veces**. Se puede elegir la **velocidad del cursor** para seguirlo con la vista. Antes de mandar un mensaje o borrar algo **para unos segundos** para que lo revises. Tiene instrucciones propias y memoria.
- **Privacidad:** necesita grabar la pantalla mientras está activo; OpenAI dice que no guarda imágenes ni audio (sí un resumen en texto si un control de seguridad marca algo).

**Lo que muestran los videos:**

1. *Video del youtuber (32 s):* juega al 2048 diciendo "abajo"; maneja Photoshop, Excel y carpetas; **te enseña señalando** ("1. Quick Selection (W) está resaltada en la barra de la izquierda…", con un cartel al lado del botón); 3× → 17× (hasta 26×); USD 100/mes con ~5 h; solo macOS, Europa en espera.
2. *Video de Humai (67 s):* una conversación que dibuja un reloj en Illustrator **paso a paso**: "abrí Illustrator" → "documento nuevo, cuadrado" → "dibujá un reloj como el de una escuela" → "agregá los números **más rápido**" → "ponele la hora actual". Después: "**mostrame ideas en la pantalla** de cómo hacer que se parezca a un reloj ferroviario suizo" → aparece una tarjeta con una lista (barras en vez de números, agujas anchas negras, segundero rojo) → "aplicalas" → "**marcalas a medida que avanzás**" → cada ítem se tilda cuando lo hace. "Puede usar programas que no conoce leyendo manuales o mirando la interfaz."

## 2. Qué tomamos y cómo, en Android

ControlXIA ya tiene la mitad del camino: maneja otras apps por accesibilidad (`ScreenControl`, `Nodes`, `Gestures`, `AppUi`), dibuja números sobre la pantalla (`ScreenNumbers`, ventana de accesibilidad), hace pedidos de varios pasos sin IA (`TaskPlanner` + `PlanRunner`), confirma lo que tiene consecuencias (`Confirmation`), escucha "pará" mientras trabaja (Vosk) y muestra una burbuja que al tocarla frena (`ListeningOverlay`).

| De Skydive | En ControlXIA | Fase |
|---|---|---|
| Velocidad: no esperar de más entre acciones | Esperar **eventos** de la app en vez de pausas fijas (hoy `SETTLE_MS` = 1,2 s después de cada toque); medir cada paso | 1 |
| Capa de dibujo: círculos, flechas, textos | **Lienzo** en una ventana de accesibilidad: resaltar, flecha + cartel, subtítulos, lista de pasos que se tildan, **dedo fantasma** que muestra dónde va a tocar | 2 |
| Velocidad del cursor | "Velocidad del dedo": tranquila / normal / rápida | 2 |
| Sesión de voz continua, corregir mientras trabaja | **Modo en vivo**: comandos cortos sin decir el nombre ("abajo", "tocá 5", "otra vez", "más rápido"), pausa/seguí, correcciones, botón ⏹ en la burbuja | 3 |
| Empieza mientras hablás | Arrancar el primer paso **seguro** (abrir una app, ir a una sección) con el resultado parcial del reconocedor | 3 |
| Siempre manda el usuario | Si tocás la pantalla, Beto **se pausa** y sigue cuando le decís "seguí" | 3 |
| Esc dos veces | ⏹ en la burbuja, "pará", y (opcional) **bajar volumen dos veces** | 3 |
| Te enseña señalando | **Modo enseñar**: "¿dónde está…?" lo circula; "enseñame a…" te guía paso a paso y espera tu toque | 4 |
| Usa programas que no conoce | **Recetas**: aprender mirando cómo lo hacés vos ("mirá cómo lo hago") y guardar lo que resolvió la IA, para repetirlo sin IA | 5 |
| Ve todo, no solo lo que la app anuncia | **OCR en el teléfono** (sin internet) para apps que no se dejan leer; **visión** opcional con el modelo configurado | 6 |
| "Mostrame ideas en la pantalla" | Tarjeta en el lienzo con lo que responde el modelo (opcional, con IA) | 6 |
| Video + audio en vivo a un modelo en tiempo real | **No por ahora**: caro, gasta batería, manda la pantalla a la nube y la app tiene que andar sin IA. Queda como prueba opcional | 7 |

**Principios que no se negocian** (vienen del PRD):

- **Todo lo cotidiano anda sin IA ni internet.** La IA es un agregado opcional (mejor cuando la hay), nunca un requisito.
- **Lo que manda, compra, borra o llama lo confirma el código** (`Confirmation`). El lienzo puede mostrar qué está por hacer, pero el "sí" sigue siendo obligatorio.
- **Manda el usuario**: cualquier toque tuyo pausa a Beto; ⏹ y "pará" frenan siempre.
- **Batería**: el modo en vivo es una **sesión** con principio y fin (se cierra sola tras un rato sin uso); los eventos extra de accesibilidad y las animaciones existen solo durante la sesión.
- **Privacidad**: no se manda la pantalla a ningún lado salvo que el usuario active la visión con IA; en apps de bancos y contraseñas Beto **no toca nada** (solo señala si se lo pedís).
- Textos en español rioplatense, cortos. El usuario odia que algo se active solo: nada de esto se dispara sin un pedido.

---

## 3. Fase 1 — Más rápido y medido (0.20.0)

**Objetivo:** que cada acción espere lo justo y saber cuánto tarda cada cosa. Es la base de todo lo demás (la "velocidad del rayo" en el teléfono sale de acá, no de la IA).

**Qué ve el usuario:** los pedidos de varios pasos y "tocá 5", "bajá", "abrí X" responden más rápido. En "Copiar diagnóstico", una línea de **velocidad** ("último pedido: 4 pasos en 3,1 s; espera promedio por paso 0,4 s; lo más lento: Mercado Libre cargando 1,8 s").

**Diseño:**

- **Espera por eventos** (`actions/ScreenSettle.kt` con Android, y la decisión en `actions/SettleDetector.kt` sin Android):
  - Después de una acción, en vez de `delay(SETTLE_MS)`, esperar a que la app **se quede quieta**: sin eventos de cambio de ventana/contenido durante `QUIET_MS` (~250 ms), con un mínimo (~120 ms, la animación del toque) y un máximo (~2,5 s, apps lentas). Si en el máximo sigue cambiando (un video, una animación eterna), seguir igual.
  - `SettleDetector` recibe tiempos de eventos y dice "quieta desde X" o "seguir esperando": se prueba en la PC con secuencias de eventos inventadas.
  - Los eventos `typeWindowContentChanged` hoy **no** están en `accessibility_service_config.xml` (y conviene que no estén siempre: son muchísimos). Activarlos **solo mientras se espera** cambiando `serviceInfo.eventTypes` en tiempo de ejecución desde `XiaAccessibilityService` (y volver a los de siempre al terminar). Si `setServiceInfo` falla en ColorOS, caer a la espera fija de hoy y anotarlo.
  - Reemplazar los `delay(SETTLE_MS)`/`delay(800)`/`delay(300)` de `ScreenControl` y las esperas equivalentes de `PlanRunner`, `AppUi`, `WhatsAppUi` donde aplique. `Nodes.waitFor` (sondeo) puede quedar, pero con aviso por evento en vez de `pollMs` fijo si es simple.
- **Medición** (`diagnostics/SpeedStats.kt`, parecido a `PowerStats`): por pedido, el tiempo desde que terminaste de hablar hasta la primera acción, cada paso (acción + espera) y el total. `AgentLog`: "VELOCIDAD paso «buscar zapatillas» 0,6 s (espera 0,4 s)". Resumen en `GestureDiagnostics` (o un `Diagnostics` general si conviene renombrar: anotarlo en §12).
- **Banco de pruebas casero** (`docs/PLAN_EN_VIVO.md` §10): 10 pedidos fijos que el usuario corre en su OPPO antes y después ("abrí WhatsApp y abrí el chat de Juan", "entrá a Mercado Libre y buscá zapatillas", "mostrá los números y tocá 3", "subí el brillo al 50"…), con el tiempo que da el diagnóstico.

**Pruebas:** `SettleDetectorTest` (quieta después de un toque simple; app que carga en tandas; animación infinita → corta en el máximo; ningún evento → corta en el mínimo). Pruebas existentes de `PlanRunner`/`ScreenControl` siguen verdes.

**Listo cuando:** ningún `delay` fijo largo queda en el camino de una acción por accesibilidad; el diagnóstico muestra la velocidad; el banco de pruebas está en §10 con columna "antes" para que el usuario la complete.

---

## 4. Fase 2 — El lienzo: Beto dibuja en la pantalla (0.21.0)

**Objetivo:** una capa encima de todo donde Beto muestra qué va a hacer y qué te quiere mostrar. No hace nada solo: es el "pizarrón" que usan las fases 3–6.

**Qué ve el usuario:**

- **Dedo fantasma:** antes de tocar algo, un punto se desliza hasta el botón y "aprieta" (un anillo que se achica); recién ahí Beto toca. Así se ve qué hace y se puede frenar. Ajuste **"Velocidad del dedo": tranquila (~600 ms) / normal (~250 ms) / rápida (sin animación)**.
- **Resaltar:** un círculo o rectángulo redondeado alrededor de un botón, con un **cartel** al lado ("Tocá acá para cambiar el tono") y una **flecha** si el cartel no entra cerca.
- **Subtítulos:** lo que Beto dice aparece escrito abajo (opcional: "Respuestas escritas en pantalla"), útil con ruido o en silencio.
- **Lista de pasos:** en un pedido de varios pasos, una tarjeta chica con los pasos ("1. Abrir Mercado Libre ✓ 2. Buscar zapatillas ⏳ 3. Ordenar por precio 4. Capturar 4"), que se van tildando (lo del reloj suizo del video).

**Diseño:**

- `actions/ScreenCanvas.kt` (Android): **una** ventana `TYPE_ACCESSIBILITY_OVERLAY` a pantalla completa, `FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE | FLAG_LAYOUT_IN_SCREEN`, con una `View` que dibuja con `Canvas` (sin Compose: es una ventana del servicio, como `ScreenNumbers`). API: `highlight(rect, label?)`, `arrow(from, to)`, `caption(text)`, `checklist(steps, current)`, `ghostTap(point): suspend` (vuelve cuando terminó la animación), `clear()`. Se esconde sola en las capturas (`VoiceBridge.withoutOverlay` ya existe: sumar el lienzo) y al apagarse la pantalla.
- `actions/CanvasLayout.kt` (**sin Android**, con pruebas): dónde poner el cartel para que no tape el botón ni se salga de la pantalla (arriba/abajo/costado según el espacio, márgenes de las barras del sistema), cuándo hace falta flecha, cómo partir el texto en líneas, posiciones de la lista (no tapar el teclado si está abierto, no tapar la burbuja). Recibe rectángulos y tamaños; devuelve rectángulos.
- `Gestures`: un `tap` que, si el lienzo está activo y la velocidad no es "rápida", primero hace `ghostTap` y después despacha el gesto. `PlanRunner` y `ScreenControl` usan ese camino.
- `PlanRunner`: publica los pasos y el actual (un `StateFlow` o callback) para la lista; al terminar, la lista queda 2 s tildada y se va.
- Ajustes (Asistente y activación → nueva sección **"En pantalla"**): velocidad del dedo, respuestas escritas, lista de pasos (prendido por defecto). Colores del tema (los tokens de `ui/theme`), con buen contraste (el usuario ya pidió arreglos de contraste en 0.14.1).
- Capturas Robolectric (`ScreenshotTest`) de la sección nueva de ajustes. El lienzo en sí no se puede capturar con Robolectric fácilmente: probar `CanvasLayout`.

**Pruebas:** `CanvasLayoutTest` (botón arriba a la izquierda → cartel abajo-derecha; botón pegado al teclado; texto largo partido; lista que no tapa la burbuja; pantalla horizontal).

**Listo cuando:** con "mostrá los números" → "tocá 5" se ve el dedo fantasma antes del toque; un pedido de 3+ pasos muestra la lista tildándose; nada del lienzo intercepta toques.

---

## 5. Fase 3 — Modo en vivo: hablarle mientras trabaja (0.22.0)

**Objetivo:** una sesión donde no hace falta decir "Beto" a cada rato, los comandos cortos se hacen **al instante** y podés corregir, pausar o frenar mientras trabaja. El equivalente de "jugar al 2048 diciendo abajo".

**Qué ve el usuario:**

- "**Beto, modo en vivo**" (o mantener apretada la burbuja) abre la sesión: la burbuja cambia a "En vivo · ⏹" y queda escuchando.
- **Comandos cortos sin nombre**, al instante (sin internet): "arriba", "abajo", "izquierda", "derecha", "atrás", "inicio", "tocá cinco", "otra vez", "más", "subí/bajá el volumen", "pausa", "seguí", "pará", "más rápido", "más despacio", "mostrá los números", "salí del modo en vivo".
- Cualquier otra cosa ("abrí el chat de Juan", "buscá zapatillas") va como pedido normal, sin decir el nombre.
- **Mientras trabaja** en un pedido de varios pasos: "esperá" lo pausa (la lista muestra ⏸), "seguí" continúa, "no, buscá zapatillas negras" corrige: pausa, toma la corrección y rehace los pasos que faltan.
- **Si tocás la pantalla** mientras Beto trabaja, se pausa solo: "Te dejo. Decime «seguí» cuando quieras". Lo tuyo siempre gana.
- **Frenar:** ⏹ en la burbuja, "pará", o (opcional, apagado por defecto) **bajar volumen dos veces seguidas**.
- **Empieza mientras hablás:** en "abrí Mercado Libre y buscá zapatillas", Mercado Libre ya se está abriendo cuando terminás de decir "zapatillas".
- La sesión se cierra sola tras **2 min sin hablar ni tocar nada** (ajustable), o con "salí del modo en vivo".

**Diseño:**

- `voice/LiveCommands.kt` (**sin Android**): la gramática de comandos cortos (lista cerrada, con variantes rioplatenses y números "tocá cinco"/"tocá 5") y su traducción a `DirectCommands.Command` existentes (`Scroll`, `Global`, `TapNumber`, `Volume`…) más los de sesión (`Pause`, `Resume`, `Repeat`, `Faster`, `Slower`, `Exit`). "otra vez"/"más" repite el último comando de movimiento.
- **Reconocimiento rápido con Vosk:** durante la sesión, el motor de Vosk (que ya está cargado para la palabra de activación) usa una **gramática** con esas frases (como hoy con las palabras de frenar). Lo que coincide con confianza se hace sin pasar por Google; lo que no, abre el reconocedor de Google (`AndroidSpeechToText`) como un pedido normal. Revisar `WakePhraseDetector`/`VoskWakeWordEngine`: probablemente convenga un detector de comandos aparte que reuse `SpeechGate` y el anillo de audio. La lógica de "¿coincide y con cuánta confianza?" va sin Android y con pruebas (como `WakePhraseDetector`).
- `service/LiveSession.kt`: estado de la sesión (abierta, pausada, último comando, último uso), cierre por inactividad, y la conexión con `WakeWordService` (no pedir el nombre mientras está abierta) y con `ListeningOverlay` (estado "En vivo", botón ⏹ que ya existe como "tocar frena").
- **Pausar / seguir / corregir un pedido en curso:** `PlanRunner` necesita poder pausarse entre pasos (un `Mutex`/`CompletableDeferred` de "seguí") y recibir una corrección: los pasos que faltan se vuelven a armar con `TaskPlanner` a partir de la corrección y lo ya hecho ("no, zapatillas negras" → la búsqueda se rehace). Empezar simple: corrección = cancelar lo que falta y hacer el pedido nuevo con el contexto (la app abierta) que `PlanRunner` ya recuerda.
- **El usuario toma el control:** `XiaAccessibilityService` ya distingue tus toques de los de Beto (`noteUserActivity`, `Gestures.lastDispatchAt`). Durante un pedido, un toque tuyo (no de Beto) → pausa. Ojo con ColorOS: verificar en el diagnóstico que los toques de Beto no se cuenten como tuyos.
- **Empezar mientras hablás:** con los resultados parciales del reconocedor (ya se usan para el "sí" rápido), si el **prefijo** ya forma un primer paso **seguro e idempotente** (`OpenApp`, abrir una sección, "mostrá los números"), hacerlo enseguida. Nunca algo con consecuencias; si al final el pedido completo es otro, no pasa nada grave (quedó una app abierta). `TaskPlanner` decide qué es seguro (función pura, con pruebas).
- **Bajar volumen dos veces (opcional):** requiere `android:canRequestFilterKeyEvents="true"` y `flagRequestFilterKeyEvents` solo durante la sesión (`serviceInfo` en tiempo de ejecución). El evento **se deja pasar** (el volumen baja igual); dos pulsaciones en < 600 ms frenan. Si ColorOS no entrega las teclas, el ajuste se muestra como "no disponible en este teléfono".
- Batería: la gramática de Vosk corre solo con la compuerta abierta (ya existe); la sesión se cierra sola; `PowerStats` suma "minutos en vivo".

**Pruebas:** `LiveCommandsTest` (variantes, números en letras, "otra vez" repite, no confunde "abajo" con "bajá el volumen"), detector de comandos con audio sintético si es viable (como las pruebas de Vosk de `docs/WAKE_WORD.md`), `TaskPlannerTest` para "primer paso seguro", `LiveSessionTest` (cierre por inactividad, pausa por toque, reanudar).

**Listo cuando:** en una sesión, "abajo" ×5 en el 2048 o en una lista se hace sin decir el nombre y sin internet; un pedido de varios pasos se puede pausar, seguir y corregir; un toque del usuario lo pausa; ⏹ y "pará" frenan siempre.

---

## 6. Fase 4 — Modo enseñar: «¿dónde está…?» y «enseñame a…» (0.23.0)

**Objetivo:** lo más llamativo de los videos. Beto no hace la tarea: **te muestra** dónde tocar, y espera a que lo hagas vos.

**Qué ve el usuario:**

- "**¿Dónde está el botón de compartir?**" / "¿dónde se cambia el tono?" → si está en pantalla, lo **circula** con un cartel ("Acá, arriba a la derecha"). Si no está, lo busca: baja la lista, o dice en qué pantalla está ("Está en Ajustes → Sonido. ¿Te llevo?").
- "**Enseñame a** mandar mi ubicación por WhatsApp" → paso a paso: circula el clip 📎, dice "tocá acá", **espera tu toque**, circula "Ubicación", y así. "Hacelo vos" → lo termina él (con las confirmaciones de siempre). "Pará" sale.
- En apps de bancos o contraseñas solo enseña: no toca nada.

**Diseño:**

- `brain/TeachCommands.kt` (**sin Android**): reconoce "¿dónde está…?", "¿dónde se…?", "enseñame a…", "mostrame cómo…", "hacelo vos", y extrae el objetivo.
- `actions/FindOnScreen.kt` (búsqueda pura sin Android sobre una lista de elementos con texto/descripción/id/rectángulo): coincidencia aproximada en español (sin tildes, plurales, sinónimos chicos: "compartir"/"share"/ícono de compartir por `viewIdResourceName`, "tres puntitos"/"más opciones"/"More options"). Devuelve el mejor candidato con un puntaje; por debajo de un umbral, "no lo veo".
- **Guías paso a paso:** reusar los pasos de `TaskPlanner`/`PlanRunner` en "modo enseñar": en vez de tocar, **resaltar el objetivo y esperar** un evento `TYPE_VIEW_CLICKED` del usuario sobre ese nodo (o un cambio de pantalla equivalente), con tiempo máximo y "¿Seguimos?" si no pasa nada. Lo que en `PlanRunner` es "tocar X" pasa a "señalar X". Las recetas de la fase 5 también se pueden enseñar.
- Lista de **apps sensibles** (`actions/SensitiveApps.kt`): paquetes de bancos argentinos comunes, billeteras (Mercado Pago, Ualá, Naranja X…), gestores de contraseñas, y cualquier ventana con `FLAG_SECURE` (no se deja capturar). Ahí `ScreenControl`/`PlanRunner` no tocan; enseñar sí. Revisarla con el usuario.
- Con IA (opcional): si el objetivo no está en ninguna parte conocida, preguntarle al modelo configurado "¿en qué pantalla/menú de esta app está X?" con la lista de elementos de la pantalla, y usar la respuesta como pista de navegación (nunca para tocar algo con consecuencias).

**Pruebas:** `TeachCommandsTest`, `FindOnScreenTest` (pantallas armadas a mano: WhatsApp, Ajustes de ColorOS, Mercado Libre), guía que espera el toque correcto e ignora toques en otro lado.

**Listo cuando:** "¿dónde está el buscador?" circula la lupa en WhatsApp, Mercado Libre y Ajustes; "enseñame a poner una alarma" guía hasta guardarla esperando cada toque.

---

## 7. Fase 5 — Recetas: aprender mirando (0.24.0)

**Objetivo:** "usa programas que no conoce". En el teléfono, sin IA: que Beto **aprenda mirando cómo lo hacés vos**, y que lo que resolvió la IA quede guardado para la próxima.

**Qué ve el usuario:**

- "**Beto, mirá cómo lo hago**" → la burbuja dice "Mirando…"; hacés la tarea a mano (abrir la app, tocar, escribir); "**listo, esto es pedir un Uber a casa**" → "Aprendí «pedir un Uber a casa». ¿La pruebo?".
- Después: "Beto, pedí un Uber a casa" → la repite sola (con el dedo fantasma y la lista de pasos), y si el último paso tiene consecuencias (confirmar el viaje), pide el "sí".
- Lo que el agente con IA resolvió bien también se ofrece guardar: "¿Lo guardo para hacerlo sin IA la próxima?".
- Ajustes → **Recetas**: ver, probar, renombrar, borrar.

**Diseño:**

- `brain/Recipe.kt` (**sin Android**): una receta = nombre + frases que la disparan + pasos. Cada paso es **por etiqueta, no por número ni coordenada**: abrir app (paquete), tocar elemento (texto/descripción/id + tipo + posición relativa como desempate), escribir (con huecos: "a {destino}"), desplazar, esperar pantalla (firma: paquete + actividad/títulos visibles). Serializable (`kotlinx.serialization`), guardado como `HomeDevices` (archivo o prefs).
- `service/RecipeRecorder.kt`: durante "mirá cómo lo hago", junta los eventos de accesibilidad del usuario (`TYPE_VIEW_CLICKED`, `TYPE_VIEW_TEXT_CHANGED`, `TYPE_VIEW_SCROLLED`, `TYPE_WINDOW_STATE_CHANGED`) con el nodo de cada uno, y los convierte en pasos. Lo que escribiste se guarda tal cual salvo que digas "esto cambia" (hueco). **Nunca** grabar en apps sensibles ni campos de contraseña (`isPassword`).
- `brain/RecipeMatcher.kt` (sin Android): "pedí un Uber a casa" / "pedime un uber al centro" → receta + valores de los huecos.
- Repetir: `PlanRunner` gana un tipo de paso "receta" que, en cada paso, **busca el elemento por etiqueta** (con `FindOnScreen` de la fase 4) y si no lo encuentra frena: "No encuentro «Confirmar» (¿cambió la app?)". Con IA configurada, puede intentar arreglar ese paso y ofrecer actualizar la receta.
- Las recetas también sirven para **enseñar** (fase 4): "enseñame a pedir un Uber".

**Pruebas:** grabación → receta a partir de secuencias de eventos inventadas; `RecipeMatcherTest`; repetición que frena si falta un elemento; nada se graba en campos de contraseña ni apps sensibles.

**Listo cuando:** se puede grabar, repetir y borrar una receta de 4–6 pasos en una app que ControlXIA no conoce, sin IA.

---

## 8. Fase 6 — Ver más y una IA más ágil (0.25.0)

**Objetivo:** las apps que no se dejan leer por accesibilidad (juegos, lienzos, algunas apps Flutter/Unity, imágenes con texto), y que el agente con IA (cuando el usuario lo activa) sea mucho más rápido.

**Qué ve el usuario:**

- "Tocá **Jugar**" en un juego donde la accesibilidad no ve nada → lo encuentra leyendo la pantalla y lo toca.
- "¿Qué dice ahí?" sobre una imagen → lo lee.
- Con IA: los pedidos que usan el agente terminan bastante más rápido; "**mostrame ideas** para el mensaje de cumpleaños" → una tarjeta en pantalla con 3 opciones; "mandá la segunda" (con "sí").

**Diseño:**

- **OCR en el teléfono** (`actions/ScreenText.kt`): captura con el servicio de accesibilidad (`takeScreenshot`, API 30+, ya se usa en `Screenshots`) → reconocimiento de texto **offline** (ML Kit Text Recognition, alfabeto latino, modelo incluido en la app; verificar el tamaño que suma al APK y la versión vigente) → lista de textos con rectángulos que se suma a lo que ve `FindOnScreen`/`ScreenControl` como elementos "vistos" (tocables por coordenada). Solo **a pedido** (cuando la accesibilidad no encuentra lo que se busca), nunca de fondo. No en ventanas `FLAG_SECURE`.
- **Visión con IA (opcional, apagada por defecto):** ajuste "Dejar que la IA vea la pantalla". Si está prendido y el proveedor configurado acepta imágenes, el agente puede pedir una captura reducida (p. ej. 720 px de alto, JPEG) junto con la lista de elementos. Requiere sumar imágenes a `ToolResult`/`ChatMessage` en `LlmProvider` y en cada proveedor (`AnthropicProvider`, `OpenAiCompatibleProvider`, `GeminiProvider`); los que no acepten imágenes siguen con texto. Avisar en Ajustes qué se manda y a quién.
- **Agente más ágil** (lo que de verdad hizo rápido a Skydive, adaptado a lo que tenemos):
  - **Respuestas en streaming** en los proveedores: ejecutar la primera herramienta apenas llega completa, sin esperar el final de la respuesta.
  - **Acciones en tanda:** una herramienta `screen_actions` con una lista ("tocá [3], escribí «hola», tocá [7]") que se hace seguida y frena en el primer resultado inesperado; menos idas y vueltas al modelo.
  - **Pantalla incremental:** después de una acción, mandar solo lo que cambió ("+ [12] botón «Enviar»; − [4]…") cuando es poco, en vez de la pantalla entera.
- **Tarjeta de ideas:** una respuesta del modelo marcada como "para mostrar" va al lienzo como tarjeta (lista numerada) además de decirse corta en voz alta; "la segunda" la toma como contexto.

**Pruebas:** convertir resultados de OCR en elementos (sin Android, con datos inventados); `screen_actions` frena en el error; el diff de pantalla; serialización de imágenes por proveedor (formato del JSON).

**Listo cuando:** "tocá Jugar" anda en un juego sin accesibilidad; con IA y visión activadas, un pedido en una app desconocida se resuelve; los pasos del agente bajan de tiempo en el diagnóstico de velocidad.

---

## 9. Fase 7 (opcional) — Prueba de una IA en tiempo real

Skydive usa un modelo que recibe video y audio a la vez. Hay APIs públicas de voz (y a veces video) en tiempo real de varios proveedores; **antes de hacer nada, verificar precios, latencia, soporte de español rioplatense, de herramientas y de imágenes al momento de implementar**. Hacer solo un **experimento** (rama aparte, sin publicar): una sesión de voz en tiempo real con las herramientas de `ScreenControl`, mandando la lista de elementos (texto) y, si el usuario lo permite, una captura chica cada tantos segundos. Medir costo por minuto, batería y velocidad contra el modo en vivo de la fase 3. Decidir con el usuario si vale la pena. Nunca reemplaza al camino sin IA.

---

## 10. Banco de pruebas de velocidad (para el usuario, en el OPPO)

Correr cada pedido 3 veces y anotar el tiempo que muestra "Copiar diagnóstico" (línea «Velocidad: último pedido…»; el primer dato es el total del pedido). La 0.19.0 no tiene esa línea: la columna «antes» se completa con cronómetro a mano en la 0.19.0 (si ya se instaló la 0.20.0, esa columna ya no se puede medir; sirve de referencia que las pausas fijas de antes sumaban 0,7 s por paso de un pedido de varios pasos, 1,2 s después de cada toque o escritura y 2,5 s después de una búsqueda). «Después» se anota con cada versión.

| # | Pedido | Antes | Después |
|---|---|---|---|
| 1 | "Abrí WhatsApp y abrí el chat de Juan" | | |
| 2 | "Entrá a Mercado Libre y buscá zapatillas" | | |
| 3 | "…ordená de menor a mayor precio" | | |
| 4 | "Mostrá los números" → "tocá 3" | | |
| 5 | "Abrí Ajustes de sonido" | | |
| 6 | "Bajá" ×5 en una lista larga | | |
| 7 | "Escribile a Juan hola, ¿todo bien?" (hasta la pregunta) | | |
| 8 | "Sacá captura de los primeros 4" (en Mercado Libre) | | |
| 9 | "Subí el brillo al 50" | | |
| 10 | "Abrí YouTube y buscá recetas de pizza" | | |

---

## 11. Riesgos y cómo se cubren

- **ColorOS:** puede ignorar `setServiceInfo` en tiempo de ejecución, no entregar teclas de volumen o matar la ventana del lienzo. Cada cosa tiene plan B (espera fija, ajuste "no disponible", recrear la ventana) y queda en el registro.
- **Falsos "toques del usuario"**: el teléfono puede generar clics/scrolls que no son tuyos (notificaciones, animaciones). Contar solo clics sobre nodos y scrolls fuera de la ventana de nuestros propios gestos; probar con el diagnóstico antes de pausar por "toque".
- **Velocidad vs. control**: la velocidad "rápida" del dedo quita la animación; por defecto "normal" para que se pueda seguir y frenar.
- **Recetas que se rompen** cuando una app se actualiza: buscar por etiqueta, frenar con un mensaje claro, ofrecer regrabar.
- **Privacidad**: OCR y visión solo a pedido; visión apagada por defecto y explicada; nada en apps sensibles.
- **Tamaño del APK** (ML Kit): medirlo; si suma mucho, bajarlo como el modelo de gestos.

## 12. Estado

- [x] Fase 1 — Más rápido y medido (0.20.0) — hecha; falta que el usuario pruebe en el OPPO y complete la columna «antes» de §10
- [x] Fase 2 — El lienzo (0.21.0) — hecha; falta probar en el OPPO cómo se ve y se comporta la ventana encima de ColorOS
- [x] Fase 3 — Modo en vivo (0.22.0) — hecha; no se probó con voz real ni en el OPPO (ver notas)
- [ ] Fase 4 — Modo enseñar (0.23.0)
- [ ] Fase 5 — Recetas (0.24.0)
- [ ] Fase 6 — Ver más y una IA más ágil (0.25.0)
- [ ] Fase 7 — Prueba en tiempo real (opcional)

### Cambios al plan durante la implementación

(Anotar acá lo que se adaptó y por qué.)

**Fase 1 (0.20.0)**

- **Sin mínimo de 120 ms; hay un «silencio» de 400 ms.** `SettleDetector(quietMs = 250, idleMs = 400, maxMs)`: si después de una acción no llega ningún aviso, se espera 400 ms y se da por hecho que no cambió nada (abrir una pantalla puede tardar cientos de ms en avisar, 120 era arriesgado). Con avisos, se espera 250 ms sin avisos nuevos. Con `acted = false` (no hubo acción: la lectura de pantalla de `screen_read`) una pantalla quieta no espera nada.
- **El tope de cada espera es la pausa fija de antes** (mínimo 400 ms), no 2,5 s: con un video o una animación que no para, nunca es más lenta que la 0.19. `ScreenSettle.await(fallbackMs)`; para las listas que cargan de a golpes, `awaitLoad` (700 ms de calma, tope 2,5 s).
- **Avisos de contenido solo mientras hacen falta.** `XiaAccessibilityService.watchContent()` agrega `TYPE_WINDOW_CONTENT_CHANGED` y baja `notificationTimeout` a 60 ms (el normal es 200: con 200 ms los avisos del mismo tipo se juntan y los 250 ms de calma no alcanzaban), y los apaga solos 8 s después de la última acción. Si el sistema no deja cambiar la configuración, se reintenta a los 60 s y mientras tanto se usan las pausas fijas.
- **Plan B por si ColorOS no manda avisos:** 8 acciones seguidas sin ningún aviso → pausas fijas por 10 min, con la línea `ESPERA no llegan avisos de la pantalla…` en el registro. El diagnóstico dice cuál de los dos modos está activo («Espera de pantalla: por avisos / pausas fijas»).
- **`Nodes.waitFor`, la espera de `DeviceControl` y el bucle de enviar audio** revisan la pantalla apenas llega un aviso (`ScreenSettle.pause`, nunca más seguido que cada 80 ms) y siguen con su `pollMs` como respaldo.
- **Quedan fijas a propósito:** los 600 ms para esconder la píldora antes de una captura de pantalla del sistema, los 350 ms entre los dos toques de «recientes», la espera de 6 s al abrir una app si no hay accesibilidad, y los sondeos de `UnlockGate`, `Screenshots`, `AlarmActions`, `MessageSender` y `CalendarActions` (no son acciones sobre otra app).
- **Capturas de pantalla:** `PlanRunner.capture` espera la calma de la pantalla y suma 500 ms fijos antes de cada foto (antes 700 ms y 1.500 ms después de cada desplazamiento): las imágenes de los resultados cargan sin avisar a la accesibilidad.
- **Medición:** `SpeedLog` (sin Android, con 6 pruebas) y `SpeedStats`; `CommandProcessor.process` abre y cierra el pedido, `PlanRunner` mide cada paso (líneas `VELOCIDAD paso…` y `VELOCIDAD pedido…` en el registro) y el diagnóstico agrega «Velocidad: …» y «Espera de pantalla: …». Se sumó a `GestureDiagnostics` sin renombrarlo.
- **No se pudo probar en el teléfono** (sin dispositivo en la sesión): lo único comprobado es la lógica (`SettleDetectorTest`, 10 pruebas; `SpeedLogTest`, 6) y que compila con lint limpio. Lo primero que hay que mirar en un diagnóstico real es la línea «Espera de pantalla» y cuántas esperas fueron «pausas fijas».

**Fase 2 (0.21.0)**

- **El dedo fantasma está en `Nodes.tap`, no en `Gestures.tap`.** `Nodes.tap(service, node)` (suspend) llama a `ScreenCanvas.pointAt` y después a `click`; todas las apps (`WhatsAppUi`, `AppUi`, `ChatUi`, `DeviceControl`, `ScreenControl`, `ScreenNumbers`) pasaron de `Nodes.click` a `Nodes.tap`. `Gestures.tap` queda sin dedo: lo usan los gestos en el aire y no tienen que ir más lentos.
- **El dedo es un mouse con nombre**, como pidió el usuario («un mouse similar al de Skydive»): puntero de flecha con una etiqueta con el nombre del asistente, un anillo que se achica al «apretar» y una onda al tocar. Colores del tema (acento oscuro de `auraColors`).
- **`FingerSpeed`**: Tranquilo (600 ms de viaje + 320 de anillo) / Normal (250 + 160) / Sin dedo (0, no hay animación). El viaje se acorta si la distancia es corta (`CanvasLayout.travelMs`).
- **Una sola ventana** `TYPE_ACCESSIBILITY_OVERLAY` (no tocable, sin foco) que se agrega cuando hay algo para dibujar y se saca sola cuando todo venció (`prune`). Se limpia al desconectarse la accesibilidad (`onUnbind`) y se esconde en las capturas (`Screenshots` y `DeviceControl.global` con `hideForShot`/`withoutCanvas`).
- **Lista de pasos**: `StepTitles` (sin Android) pone títulos cortos a cada `TaskPlanner.Step`; `PlanRunner` la muestra solo si el plan tiene 2 pasos o más y marca el que falló.
- **Subtítulos**: los escribe `WakeWordService.deliverReply` con el texto ya enmascarado (`shown`), así que con el teléfono bloqueado no sale nada privado. Solo si la app no está a la vista.
- **«Ver cómo se ve»** en Ajustes → Asistente y activación → «En pantalla» corre `ScreenCanvas.demo()` (el dedo va a tres lugares y sale una lista).
- **Arreglo del «controlar pantalla no está soportado»** (pedido del usuario con captura): la causa era que el prompt de `LlmPlanner` no sabía nada del control de pantalla y el modelo contestaba `cannot`. Dos arreglos: `DirectCommands.ScreenAbout` (respuesta local sin IA: «Sí. Mirá.» y la demo) y el prompt, que ahora conoce «mostrá los números / tocá N / mantené apretado N» y tiene prohibido decir que no está soportado.
- **No se pudo probar en el teléfono**: queda sin comprobar cómo se ve la ventana en ColorOS (la barra de estado, el recorte de la cámara frontal, el teclado), si el anillo y la flecha se ven bien sobre fondos claros y cuánto pesa la animación en la batería. Lo comprobado: `CanvasLayoutTest` (17 pruebas), `StepTitlesTest` (7), las frases nuevas en `DirectCommandsTest` y el prompt en `LlmPlannerTest`; compila con lint sin errores.
- **No se sumó captura Robolectric de la sección «En pantalla»** (el plan lo pedía): `ScreenshotTest` no entra a esa pantalla interna de ajustes y no vale la pena armar el recorrido solo para eso. Queda como pendiente chico.

**Fase 3 (0.22.0)**

- **Un solo oído nuevo, `VoskLiveEngine`**, que no se corta al oír algo (el motor del nombre sí). Gramática cerrada (`LiveCommands.PHRASES`, solo con las palabras que el modelo conoce: `LiveCommands.usable`) + el nombre + `[unk]`. Decide `LiveHearing.decide` (pura, con pruebas sobre JSON de Vosk).
- **Lo que no es un comando no se pierde**: el audio desde el último silencio se vuelve a decodificar con el vocabulario completo y, si empieza con un verbo de pedido (`LiveCommands.looksLikeRequest`), sigue el camino normal sin nombre. Si no, se ignora (charla de fondo, tele). Diferencia con el plan: el plan abría el reconocedor de Google, pero a esa altura ya habías terminado de hablar. Costo: esos pedidos se entienden con el modelo chico de Vosk (menos preciso que Google); lo que manda algo igual pide «sí».
- **Mientras trabaja**, el oído pasa a `working = true`: solo «esperá», «seguí», «pará» y correcciones (`no, …`/`mejor …`). Reemplaza al motor de «pará» en esa etapa.
- **Pausar entre pasos**: `PlanControl` (`checkpoint` antes de cada paso); la lista muestra ⏸ en el paso. No frena un paso a la mitad. «Pausa»/«seguí» sin pedido en marcha son pausa/play de la música o el video.
- **Corregir = pedido nuevo con la app del anterior** (`CommandProcessor.correct` → `TaskPlanner.plan(app = …)`), como proponía el plan («empezar simple»): no rehace los pasos que faltaban (por ejemplo el orden por precio).
- **Tu toque pausa solo en el modo en vivo** y solo cuenta clics (no deslizamientos: los carruseles y videos se mueven solos). `TouchJudge` descarta los avisos que llegan hasta 1,5 s después de una acción de Beto (`XiaAccessibilityService.noteOwnAction()` en `Nodes.click`, `Gestures`, enviar y cámara). El diagnóstico dice «toques tuyos N, de Beto ignorados M»: **mirarlo en el OPPO**; si «tuyos» sube solo, ColorOS manda los avisos fuera de la ventana. La pausa llega al próximo paso, no corta el actual.
- **Empezar mientras hablás** (`EarlyStart`): solo «abrí X y…» (nunca algo con consecuencias) y solo en el camino con nombre (Google manda parciales; Vosk no). Se apaga en ajustes.
- **Bajar el volumen dos veces** (apagado por defecto): `canRequestFilterKeyEvents` en el XML y `FLAG_REQUEST_FILTER_KEY_EVENTS` solo durante la sesión; la tecla siempre sigue su camino. Sin probar si ColorOS entrega las teclas.
- **Entrar**: «modo en vivo» (`DirectCommands.LiveMode`), mantener apretada la burbuja o el botón de Ajustes. **Salir**: «salí», tocar la burbuja (si estaba quieta; si trabajaba, primero frena), o solos tras 1/2/5/10 min sin usarlo. En vivo no hay ronda de conversación sin nombre con Google, salvo si hace una pregunta.
- **Silencioso**: los comandos no hablan; el resultado va en la burbuja y como subtítulo.
- **No se hizo**: «minutos en vivo» en `PowerStats` (está en `LiveStats`, línea «En vivo» del diagnóstico); prueba con audio sintético y el modelo real (no hay modelo en el entorno).
