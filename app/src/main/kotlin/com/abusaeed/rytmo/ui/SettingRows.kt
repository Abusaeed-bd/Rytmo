package com.abusaeed.rytmo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.R

/** A titled group of rows. */
@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, Modifier.padding(start = 6.dp), color = Palette.Brand, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Column(
            Modifier.fillMaxWidth().clip(shape).background(Palette.Card).border(1.dp, Palette.Line, shape),
            content = content,
        )
    }
}

@Composable
fun Divide() {
    // Starts where the text does, past the icon.
    HorizontalDivider(Modifier.padding(start = TEXT_START, end = 16.dp), color = Palette.Line)
}

/** Where a row's text begins: padding, icon and gap. */
val TEXT_START = 64.dp

/** A still icon on a soft square of its own colour. */
@Composable
fun Badge(glyph: String, tint: Color) {
    Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        GlyphIcon(glyph, tint, 20.dp)
    }
}

/** A few short choices side by side, changed with one tap. */
@Composable
fun <T> SegmentRow(
    title: String,
    icon: String,
    tint: Color,
    options: List<Pair<T, String>>,
    selected: T,
    choose: (T) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Badge(icon, tint)
        Text(title, Modifier.weight(1f), fontSize = 15.sp)
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).background(Palette.Line.copy(alpha = 0.6f)).padding(3.dp).selectableGroup(),
        ) {
            options.forEach { (option, label) ->
                val on = option == selected
                Text(
                    label,
                    Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (on) Palette.Brand else Color.Transparent)
                        .selectable(selected = on, role = Role.RadioButton) { if (!on) choose(option) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    color = if (on) Palette.Card else Palette.Muted,
                    fontSize = 13.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun SettingRow(
    title: String,
    value: String? = null,
    sub: String? = null,
    color: Color = Palette.Ink,
    onClick: (() -> Unit)? = null,
    icon: String? = null,
    tint: Color = Palette.Brand,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Badge(icon, tint)
        Column(Modifier.weight(1f)) {
            Text(title, color = color, fontSize = 15.sp)
            if (sub != null) Muted(sub)
        }
        if (value != null) Text(value, color = Palette.Muted, fontSize = 14.sp)
        if (trailing != null) trailing() else if (onClick != null) Text("›", color = Palette.Muted, fontSize = 20.sp)
    }
}

@Composable
fun SwitchRow(
    title: String,
    on: Boolean,
    change: (Boolean) -> Unit,
    sub: String? = null,
    enabled: Boolean = true,
    icon: String? = null,
    tint: Color = Palette.Brand,
) {
    SettingRow(title, sub = sub, icon = icon, tint = tint, trailing = { Switch(checked = on, onCheckedChange = change, enabled = enabled) })
}

/** A row that opens a list to pick one from. */
@Composable
fun <T> ChoiceRow(title: String, options: List<Pair<T, String>>, selected: T, choose: (T) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    SettingRow(title, options.firstOrNull { it.first == selected }?.second, onClick = { open = true })
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    options.forEach { (option, label) ->
                        val pick = {
                            open = false
                            if (option != selected) choose(option)
                        }
                        Row(Modifier.fillMaxWidth().clickable(onClick = pick), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = option == selected, onClick = pick)
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(tr("Cancel", "বাতিল")) } },
        )
    }
}

data class Field(val label: String, val initial: String, val number: Boolean = true)

/** Asks for a few values. Save stays off until [read] can make sense of them. */
@Composable
fun <T : Any> FieldsDialog(
    title: String,
    fields: List<Field>,
    read: (List<String>) -> T?,
    save: (T) -> Unit,
    dismiss: () -> Unit,
    note: String? = null,
) {
    var values by remember { mutableStateOf(fields.map { it.initial }) }
    val result = read(values)
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fields.forEachIndexed { i, field ->
                    OutlinedTextField(
                        value = values[i],
                        onValueChange = { text -> values = values.toMutableList().also { it[i] = text.take(40) } },
                        label = { Text(field.label) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (field.number) KeyboardType.Decimal else KeyboardType.Text,
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (note != null) Muted(note)
            }
        },
        confirmButton = {
            TextButton(onClick = { result?.let(save); dismiss() }, enabled = result != null) { Text(tr("Save", "সেভ")) }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text(tr("Cancel", "বাতিল")) } },
    )
}

/** The first letter of the name in a circle, or a person icon. */
@Composable
fun Avatar(name: String, size: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(size.dp).clip(CircleShape).background(Palette.BrandSoft), contentAlignment = Alignment.Center) {
        val photo = LocalPhoto.current
        val first = name.trim()
        if (photo != null) {
            Image(photo, tr("Your photo", "আপনার ছবি"), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (first.isEmpty()) {
            Icon(painterResource(R.drawable.ic_person), tr("Profile", "প্রোফাইল"), Modifier.size((size * 0.6f).dp), tint = Palette.Brand)
        } else {
            Text(
                first.substring(0, first.offsetByCodePoints(0, 1)).uppercase(),
                color = Palette.Brand,
                fontSize = (size * 0.42f).sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
