# ControlXIA

Asistente de voz para Android en español rioplatense. **Leé primero [docs/PRD.md](docs/PRD.md)**: producto, decisiones, preferencias del usuario, cómo se compila y entrega, y qué falta. Arquitectura en [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

- Rama de trabajo: `claude/voice-control-app-planning-f1uhhu` (commit y push ahí; sin PRs salvo pedido).
- Compilar y probar: `./gradlew testDebugUnitTest lintDebug assembleDebug -Pcontrolxia.abis=arm64-v8a -q`
- Entregar: subir `versionCode`/`versionName`, commit, push, zip del APK arm64 y mandarlo; responder en español.
- **En cada entrega, además, un resumen técnico de los cambios** (pedido del usuario, vale para todos sus proyectos): qué archivos y clases se tocaron o crearon, qué funciones clave se usaron o agregaron, cómo quedó organizado el código (qué es lógica sin Android, qué es Android, dónde se enchufa) y qué pruebas se sumaron.
- Nunca commitear secretos (`keystore.properties`, `*.jks`) ni identificadores de modelos.
- Al terminar una versión, actualizar `docs/PRD.md` (estado, historial, pendientes).
- Lo próximo es el plan **«Beto en vivo»**: [docs/PLAN_EN_VIVO.md](docs/PLAN_EN_VIVO.md). Una fase por versión, en orden; tildar la fase y anotar cambios al plan ahí mismo.
