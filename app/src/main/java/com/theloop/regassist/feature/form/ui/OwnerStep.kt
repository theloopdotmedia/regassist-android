package com.theloop.regassist.feature.form.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.AppSwitch
import com.theloop.regassist.core.ui.LabeledValue
import com.theloop.regassist.core.ui.SectionCard
import com.theloop.regassist.core.ui.UppercaseTransformation
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.OwnershipType
import com.theloop.regassist.feature.form.domain.RelationType
import com.theloop.regassist.feature.form.domain.applies

/** Items 1, 2, 4A and 5(A) to 9B. Addresses (3 to 5) have their own step. */
@Composable
internal fun OwnerStep(
    form: Form20,
    context: FormFieldContext,
    onRelationTypeChange: (RelationType) -> Unit,
    onOwnershipTypeChange: (OwnershipType) -> Unit,
    onBornOutsideIndiaChange: (Boolean) -> Unit,
) {
    val owner = form.owner
    SectionCard(title = stringResource(R.string.section_owner)) {
        FormTextField(Form20Field.FullName, owner.fullName, context, NameKeyboard)
        FormDropdown(
            field = Form20Field.RelationType,
            options = RelationType.entries,
            selected = owner.relationType,
            optionLabel = { it.label },
            onSelect = onRelationTypeChange,
            context = context,
        )
        FormTextField(Form20Field.RelationName, owner.relationName, context, NameKeyboard)
        // The date of birth is optional; when given, the age is worked out from it.
        FormDateField(Form20Field.DateOfBirth, owner.dateOfBirth, context)
        if (owner.dateOfBirth == null) {
            FormTextField(Form20Field.Age, owner.age, context, NumberKeyboard, helperText = R.string.helper_age)
        } else {
            LabeledValue(label = stringResource(Form20Field.Age.label), value = form.displayValue(Form20Field.Age))
        }
        FormDropdown(
            field = Form20Field.OwnershipType,
            options = OwnershipType.entries,
            selected = owner.ownershipType,
            optionLabel = { it.label },
            onSelect = onOwnershipTypeChange,
            context = context,
        )
    }
    SectionCard(title = stringResource(R.string.section_contact)) {
        FormTextField(Form20Field.Mobile, owner.mobile, context, NumberKeyboard)
        FormTextField(
            field = Form20Field.Pan,
            value = owner.pan,
            context = context,
            keyboardOptions = CodeKeyboard,
            helperText = R.string.helper_pan,
            visualTransformation = UppercaseTransformation,
        )
        FormTextField(Form20Field.PlaceOfBirth, owner.placeOfBirth, context, TextKeyboard)
        AppSwitch(
            checked = owner.bornOutsideIndia,
            onCheckedChange = onBornOutsideIndiaChange,
            label = stringResource(R.string.label_born_outside_india),
            description = stringResource(R.string.description_born_outside_india),
        )
        AnimatedVisibility(visible = form.applies(Form20Field.MigratedOn)) {
            FormDateField(Form20Field.MigratedOn, owner.migratedOn, context)
        }
    }
    SectionCard(title = stringResource(R.string.section_nominee)) {
        FormTextField(Form20Field.NomineeName, owner.nomineeName, context, NameKeyboard)
        FormTextField(Form20Field.NomineeRelationship, owner.nomineeRelationship, context, NameKeyboard)
    }
}
