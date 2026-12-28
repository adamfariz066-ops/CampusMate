package com.example.campusmate

import android.view.View
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.example.campusmate.databinding.ViewErrorBinding
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputLayout
import java.text.DateFormat

/** Shows the red error card with a Retry button. Without [onCancel] the card only offers Retry. */
fun ViewErrorBinding.show(
    @StringRes title: Int,
    message: String?,
    onCancel: (() -> Unit)? = null,
    onRetry: () -> Unit,
) {
    tvErrorTitle.setText(title)
    tvErrorMessage.text = message
    btnErrorCancel.isVisible = onCancel != null
    btnErrorCancel.setOnClickListener { hide(); onCancel?.invoke() }
    btnErrorRetry.setOnClickListener { hide(); onRetry() }
    root.isVisible = true
}

fun ViewErrorBinding.hide() {
    root.isVisible = false
}

/** INVISIBLE rather than GONE, so the screen does not jump when loading starts and stops. */
fun View.showProgress(show: Boolean) {
    visibility = if (show) View.VISIBLE else View.INVISIBLE
}

/** Fills the group with one chip per option. The first option must be null, meaning "no filter". */
fun <T> ChipGroup.setFilters(options: List<T?>, selected: T?, label: (T?) -> Int, onChange: (T?) -> Unit) {
    options.forEachIndexed { index, option ->
        val chip = Chip(context, null, com.google.android.material.R.attr.chipStyle)
        chip.id = index + 1 // stable, so the selection survives rotation
        chip.setText(label(option))
        chip.isCheckable = true
        chip.isChecked = option == selected
        addView(chip)
    }
    setOnCheckedStateChangeListener { _, ids -> ids.firstOrNull()?.let { onChange(options[it - 1]) } }
}

/** Shows [message] under the field, or clears the previous error when the check passed. */
fun TextInputLayout.check(valid: Boolean, @StringRes message: Int): Boolean {
    error = if (valid) null else context.getString(message)
    return valid
}

fun TextView.showCategoryAndStatus(record: CampusRecord) {
    text = context.getString(
        R.string.category_and_status,
        context.getString(record.category.label),
        context.getString(record.status.label),
    )
}

val CampusRecord.dateText: String
    get() = DateFormat.getDateInstance(DateFormat.MEDIUM).format(createdAt)
