package com.controlxia.app.brain

import com.controlxia.app.brain.TaskPlanner.Step

/**
 * Cómo se llama cada paso de un pedido en la lista que Beto muestra en
 * pantalla mientras trabaja ("Abrir Mercado Libre", "Buscar «zapatillas»"…).
 * Sin Android: texto corto en español, a partir de lo que entendió
 * [TaskPlanner].
 */
object StepTitles {

    private const val MAX = 42

    fun of(step: Step): String = short(
        when (step) {
            is Step.Direct -> direct(step.command)
            is Step.Skill -> skill(step.skill)
            is Step.Search -> "Buscar «${step.query}»"
            is Step.Sort -> if (step.order == "price_low") "Ordenar de menor a mayor precio" else "Ordenar de mayor a menor precio"
            is Step.Capture -> step.items?.let { "Sacar captura de los primeros $it" } ?: "Sacar captura"
            is Step.SaveNote -> "Guardar en una nota"
            is Step.OpenChat -> "Abrir el chat de ${step.name}"
            is Step.Write -> "Escribir «${step.text}»"
            Step.SendWritten -> "Mandar el mensaje"
            is Step.SendHere -> "Mandar «${step.text}»"
            is Step.AudioHere -> "Mandar un audio"
        },
    )

    private fun direct(command: DirectCommands.Command): String = when (command) {
        is DirectCommands.OpenApp -> "Abrir ${titleCase(command.name)}"
        is DirectCommands.Global -> when (command.action) {
            DirectCommands.GlobalAction.BACK -> "Volver"
            DirectCommands.GlobalAction.HOME -> "Ir al inicio"
            DirectCommands.GlobalAction.RECENTS -> "Ver las apps recientes"
            DirectCommands.GlobalAction.NOTIFICATIONS -> "Ver las notificaciones"
            DirectCommands.GlobalAction.QUICK_SETTINGS -> "Abrir los ajustes rápidos"
            DirectCommands.GlobalAction.LOCK -> "Bloquear el teléfono"
            DirectCommands.GlobalAction.SCREENSHOT -> "Sacar una captura"
            DirectCommands.GlobalAction.POWER_MENU -> "Abrir el menú de apagado"
            DirectCommands.GlobalAction.SPLIT_SCREEN -> "Dividir la pantalla"
        }
        is DirectCommands.Scroll -> when (command.direction) {
            DirectCommands.Direction.DOWN -> "Bajar"
            DirectCommands.Direction.UP -> "Subir"
            DirectCommands.Direction.LEFT -> "Deslizar a la izquierda"
            DirectCommands.Direction.RIGHT -> "Deslizar a la derecha"
        }
        is DirectCommands.Numbers -> if (command.show) "Mostrar los números" else "Ocultar los números"
        is DirectCommands.TapNumber -> "Tocar el ${command.number}"
        is DirectCommands.TapLabel -> "Tocar «${command.label}»"
        is DirectCommands.Type -> "Escribir «${command.text}»"
        is DirectCommands.Volume -> "Cambiar el volumen"
        is DirectCommands.Brightness -> "Cambiar el brillo"
        is DirectCommands.Flashlight -> "Linterna"
        is DirectCommands.Toggle -> "Cambiar un ajuste"
        is DirectCommands.Camera -> "Usar la cámara"
        is DirectCommands.Media -> "Controlar la música"
        else -> "Hacer lo que pediste"
    }

    private fun skill(skill: LocalSkills.Skill): String = when (skill) {
        is LocalSkills.ReadMessages -> "Leer los mensajes"
        is LocalSkills.ReplyLast -> "Responder el último mensaje"
        is LocalSkills.Answer -> "Responder"
        is LocalSkills.Tool -> when (skill.name) {
            "app_search", "search_in_app" -> (skill.args["query"] as? String)?.let { "Buscar «$it»" } ?: "Buscar"
            "whatsapp_open_chat" -> (skill.args["name"] as? String)?.let { "Abrir el chat de $it" } ?: "Abrir un chat"
            "send_audio" -> "Mandar un audio"
            "send_message" -> "Mandar un mensaje"
            "read_messages" -> "Leer los mensajes"
            "set_alarm" -> "Poner una alarma"
            "set_timer" -> "Poner un temporizador"
            "open_app" -> (skill.args["app_name"] as? String)?.let { "Abrir ${titleCase(it)}" } ?: "Abrir una app"
            else -> "Hacer lo que pediste"
        }
        LocalSkills.JustTheName, LocalSkills.Repeat -> "Responder"
    }

    /** "mercado libre" → "Mercado Libre". */
    private fun titleCase(text: String): String =
        text.trim().split(Regex("\\s+")).joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

    private fun short(text: String): String = if (text.length <= MAX) text else text.take(MAX - 1).trimEnd() + "…"
}
