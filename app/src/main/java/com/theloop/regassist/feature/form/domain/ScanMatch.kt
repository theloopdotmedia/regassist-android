package com.theloop.regassist.feature.form.domain

/**
 * The most likely value for [field] in text lines read by the camera, or null if none passes the
 * validator. Only chassis and engine numbers can be scanned.
 */
fun bestScanMatch(field: Form20Field, lines: List<String>): String? = when (field) {
    Form20Field.ChassisNumber -> bestChassis(lines)
    Form20Field.EngineOrMotorNumber -> bestEngine(lines)
    else -> error("$field can't be scanned")
}

// Text recognition splits on spaces and punctuation, e.g. "VIN: MA1 TA2B3C4D567890".
private val separators = Regex("[^A-Za-z0-9]+")

private fun tokens(line: String) = line.uppercase().split(separators).filter { it.isNotEmpty() }

/**
 * A VIN may be printed in groups, so runs of adjacent tokens on a line are joined. VINs never
 * contain I, O or Q, so those are read as the digits they're mistaken for. The candidate needing
 * the fewest such corrections wins.
 */
private fun bestChassis(lines: List<String>): String? =
    lines.asSequence()
        .flatMap { tokenRuns(tokens(it)) }
        .filter { it.length == Form20Validator.CHASSIS_LENGTH }
        .map { raw -> raw.map { vinLookalikes[it] ?: it }.joinToString("") to raw.count { it in vinLookalikes } }
        .filter { (vin, _) -> Form20Validator.chassisError(vin) == null }
        .minByOrNull { (_, corrections) -> corrections }
        ?.first

private val vinLookalikes = mapOf('I' to '1', 'O' to '0', 'Q' to '0')

/** Every run of adjacent tokens, joined, that's no longer than a VIN. */
private fun tokenRuns(tokens: List<String>): Sequence<String> = sequence {
    for (start in tokens.indices) {
        var joined = ""
        for (end in start until tokens.size) {
            joined += tokens[end]
            if (joined.length > Form20Validator.CHASSIS_LENGTH) break
            yield(joined)
        }
    }
}

/**
 * Engine numbers have no fixed format, so any alphanumeric token would pass the validator. Labels
 * and model names are ruled out by also requiring letters and digits and a minimum length; the
 * longest such token wins. A token that is a valid VIN is the chassis number, not the engine's.
 */
private fun bestEngine(lines: List<String>): String? =
    lines.asSequence()
        .flatMap { tokens(it) }
        .filter { it.length >= ENGINE_MIN_LENGTH && it.any(Char::isLetter) && it.any(Char::isDigit) }
        .filter { Form20Validator.engineError(it) == null }
        .filterNot { it.length == Form20Validator.CHASSIS_LENGTH && Form20Validator.chassisError(it) == null }
        .maxByOrNull { it.length }

// Shorter tokens are usually model codes such as "BS6" or "125CC".
private const val ENGINE_MIN_LENGTH = 6
