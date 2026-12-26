package com.repform.app

import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.*
import java.text.DecimalFormatSymbols
import java.time.*
import java.time.format.*
import java.time.temporal.WeekFields
import java.util.Locale

internal fun firstDay(locale:Locale=Locale.getDefault())=WeekFields.of(locale).firstDayOfWeek.value
internal fun localDateText(day:LocalDate,pattern:String,locale:Locale=Locale.getDefault()):String{
    if(pattern=="dd/MM/yyyy")return day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale))
    if(pattern=="d MMM" || pattern=="d MMM yyyy")return day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    val year=if("MMM" in pattern && 'y' !in pattern && 'd' in pattern && day.year!=LocalDate.now().year)" yyyy" else ""
    return day.format(DateTimeFormatter.ofPattern(pattern+year,locale))
}

internal fun Context.clockText(value:String):String{
    if(!validClock(value))return value
    val at=LocalTime.parse(value)
    val format=if(DateFormat.is24HourFormat(this))"HH:mm" else "h:mm a"
    return at.format(DateTimeFormatter.ofPattern(format,Locale.getDefault()))
}

@Composable internal fun TimeEntry(label:String,value:String,change:(String)->Unit){
    val c=LocalContext.current
    val sheet=LocalSheet.current
    Link(label+" · "+c.clockText(value).ifBlank {"Choose time"},"Clock3"){
        val at=if(validClock(value))LocalTime.parse(value) else LocalTime.now()
        TimePickerDialog(c,{_,h,m->sheet?.edited=true;change(h.pad()+":"+m.pad())},at.hour,at.minute,DateFormat.is24HourFormat(c)).show()
    }
}

internal fun separator(locale:Locale=Locale.getDefault())=DecimalFormatSymbols.getInstance(locale).decimalSeparator
private val decimals=Regex("""(?<![\w.])(\d+)\.(\d+)(?![\w.])""")
internal fun String.regionalNumbers(mark:Char)=if(mark=='.' || '.' !in this || "://" in this)this
    else decimals.replace(this){it.value.replace('.',mark)}
internal val decimalField=VisualTransformation {s->
    TransformedText(AnnotatedString(s.text.replace('.',separator())),OffsetMapping.Identity)
}
