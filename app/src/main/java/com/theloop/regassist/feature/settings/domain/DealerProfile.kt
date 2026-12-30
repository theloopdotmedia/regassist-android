package com.theloop.regassist.feature.settings.domain

import com.theloop.regassist.feature.form.domain.Address
import com.theloop.regassist.feature.form.domain.AddressPart
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.Form20Validator

/** The dealership, entered once in Settings and printed as Form 20 item 10 on every form. */
data class DealerProfile(
    val name: String = "",
    val address: Address = Address(),
)

/** The dealer's name, then each part of its address. */
enum class DealerField(val addressPart: AddressPart?) {
    Name(null),
    Line1(AddressPart.Line1),
    Line2(AddressPart.Line2),
    City(AddressPart.City),
    District(AddressPart.District),
    State(AddressPart.State),
    PinCode(AddressPart.PinCode),
}

/** Errors for the trimmed profile; empty when it's complete enough to print. */
fun DealerProfile.errors(): Map<DealerField, FieldError> = buildMap {
    if (name.isBlank()) put(DealerField.Name, FieldError.Required)
    val addressErrors = Form20Validator.addressErrors(address.trimmed())
    DealerField.entries.forEach { field ->
        field.addressPart?.let(addressErrors::get)?.let { put(field, it) }
    }
}

fun DealerProfile.trimmed(): DealerProfile = copy(name = name.trim(), address = address.trimmed())
