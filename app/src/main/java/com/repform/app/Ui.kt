package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlin.math.*

import android.app.DatePickerDialog
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.*
import java.time.LocalDate

val Ink @Composable get()=if(theme.light)Color(0xff101721) else if(theme.contrast)Color.White else Color(0xfff5f6f7)
val Sub @Composable get()=if(theme.light)Color(0xff445263) else if(theme.contrast)Color.White else Color(0xffa4aab1)
val Red @Composable get()=if(theme.light)Color(0xffa3230e) else Color(0xffff967c)
val Dark @Composable get()=if(theme.light)Color.White else Color(0xff11170b)
val shape=RoundedCornerShape(16.dp)
val soft=RoundedCornerShape(12.dp)
val regular=FontFamily(Font(R.font.inter),Font(R.font.inter_bold,FontWeight.Bold))
val display=FontFamily(Font(R.font.cond,FontWeight.Bold))
val mark=FontFamily(Font(R.font.mark,FontWeight.Bold))
internal fun Prefs.useLight(systemDark:Boolean)=!black && (appearance=="Light" || appearance=="System" && !systemDark)
@Composable fun DarkSurface(body:@Composable ()->Unit){
    val p=app.s.prefs
    CompositionLocalProvider(LocalPalette provides if(theme.light)Palette(p.copy(appearance="Dark")) else theme,content=body)
}
class Palette(p:Prefs,systemDark:Boolean=true){
    val light=p.useLight(systemDark)
    val contrast=p.appearance=="High contrast"
    val accent=if(light)when(p.accent){
        "#72d9ff"->Color(0xff005e86)
        "#fdb375"->Color(0xff923c00)
        "#c3adff"->Color(0xff613495)
        else->Color(0xff326400)
    }else if(contrast)Color.Yellow else Color(android.graphics.Color.parseColor(p.accent))
    val bg=if(light)Color(0xfff4f6f8) else if(p.black || contrast)Color.Black else Color(0xff0d0f11)
    val panel=if(light)Color.White else if(p.black || contrast)Color(0xff101113) else Color(0xff181b1e)
    val line=if(light)Color(0xffbcc6ce) else if(contrast)Color.White else if(p.black)Color(0xff252628) else Color(0xff2d3136)
    val chip=if(light)Color(0xffe0e7ec) else if(p.black || contrast)Color(0xff1c1d20) else Color(0xff25292e)
}
val LocalPalette=compositionLocalOf<Palette>{error("no theme")}
val theme @Composable get()=LocalPalette.current
val LocalApp=staticCompositionLocalOf<MainActivity>{error("no activity")}
val app @Composable get()=LocalApp.current.also { it.revision }
@Composable fun Txt(s:String,size:Int=16,bold:Boolean=false,color:Color=Ink,modifier:Modifier=Modifier,
    spacing:Float=if(bold)-.02f*size else 0f,line:Float=size*1.45f,font:FontFamily=regular,align:TextAlign=TextAlign.Start){
    val decimal=remember(LocalConfiguration.current){separator()}
    val units=app.s.prefs.alternateUnits
    val formatted=remember(s,units,decimal){s.inUnits(units).regionalNumbers(decimal)}
    val text=localized(formatted)
    BasicText(text,modifier,style=TextStyle(color=color,fontSize=size.sp,fontFamily=font,fontWeight=if(bold)FontWeight.Bold else FontWeight.Normal,
        lineHeight=line.sp,letterSpacing=spacing.sp,textAlign=align,platformStyle=PlatformTextStyle(includeFontPadding=false),
        lineHeightStyle=LineHeightStyle(LineHeightStyle.Alignment.Center,LineHeightStyle.Trim.None)))
}
lateinit var icons:Map<String,String>
internal fun actionName(name:String)=when(name){
    "Repeat2"->"Substitute exercise"
    "ChevronLeft","StepBack"->"Previous"
    "ChevronRight","StepForward"->"Next"
    "ChevronDown"->"Show choices"
    "Trash2"->"Remove"
    "Pencil","SquarePen"->"Edit"
    "X"->"Close"
    "Clock3"->"Time"
    "CircleCheck","Check"->"Completed"
    "ListChecks"->"Workout lineup"
    "Volume2"->"Sound on"
    "VolumeX"->"Sound off"
    "NotebookPen"->"Notes"
    "SlidersHorizontal"->"Options"
    "CalendarDays","CalendarRange"->"Calendar"
    "Undo2"->"Undo"
    "RotateCcw"->"Reset"
    else->name.replace(Regex("([a-z])([A-Z])"),"$1 $2").trimEnd {it.isDigit()}
}
@Composable fun Icon(name:String,size:Int=19,color:Color=Sub,fill:Boolean=false){
    val path=remember(name){androidx.core.graphics.PathParser.createPathFromPathData(icons.getValue(name)).asComposePath()}
    Canvas(Modifier.size(size.dp)){
        val factor=this.size.width/24f
        drawContext.canvas.save()
        drawContext.canvas.scale(factor,factor)
        if(fill)drawPath(path,color)
        drawPath(path,color,style=Stroke(1.85f,cap=StrokeCap.Round,join=StrokeJoin.Round))
        drawContext.canvas.restore()
    }
}
@Composable fun Gap(h:Int)=Spacer(Modifier.height(h.dp))
@Composable fun Space(w:Int)=Spacer(Modifier.width(w.dp))
@Composable fun Dot(color:Color){Box(Modifier.size(9.dp).background(color,CircleShape));Space(5)}
@Composable fun Divider()=Box(Modifier.fillMaxWidth().height(1.dp).background(theme.line))
@Composable fun Round(icon:String,size:Int=40,outline:Boolean=false,flat:Boolean=false,background:Color=theme.chip,label:String=actionName(icon),action:()->Unit){
    val description=localized(label)
    Box(Modifier.size(maxOf(size,48).dp).semantics {contentDescription=description}.clip(CircleShape).then(when{outline->Modifier.border(1.dp,theme.line,CircleShape);flat->Modifier;else->Modifier.background(background)})
        .clickable(role=Role.Button,onClick=action),contentAlignment=Alignment.Center){ Icon(icon,if(size<31)16 else 19,Ink) }
}
@Composable fun Link(s:String,icon:String="",color:Color=theme.accent,spoken:String?=null,action:()->Unit){
    val description=localized(spoken?:if(s.isEmpty())actionName(icon) else "")
    Row(Modifier.heightIn(min=44.dp).semantics {if(description.isNotEmpty())contentDescription=description}.clip(soft).clickable(role=Role.Button,onClick=action),verticalAlignment=Alignment.CenterVertically){
        if(icon.isNotBlank()){Icon(icon,17,color);Space(6)}
        Txt(s,13,true,color)
    }
}
@Composable fun Btn(s:String,modifier:Modifier=Modifier,icon:String="",primary:Boolean=true,enabled:Boolean=true,start:Boolean=false,action:()->Unit){
    val color=if(primary)Dark else Ink
    Row(modifier.then(if(start)Modifier else Modifier.fillMaxWidth()).heightIn(min=if(start)45.dp else 48.dp)
        .alpha(if(enabled)1f else .45f).clip(soft).background(if(primary)theme.accent else theme.chip)
        .then(if(primary)Modifier else Modifier.border(1.dp,theme.line,soft)).clickable(enabled,role=Role.Button,onClick=action)
        .padding(horizontal=if(start)19.dp else 10.dp,vertical=if(start)11.dp else 12.dp),
        horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
        if(icon!=""){Icon(icon,if(start)17 else 19,color,start);Space(8)}
        Txt(s,if(start)14 else 15,true,color,align=TextAlign.Center)
    }
}
internal data class FormSubmit(val label:String,val icon:String,val enabled:Boolean,val action:()->Unit)
internal fun submitLabel(label:String)=label.substringBefore(' ') in
    setOf("Save","Log","Apply","Verify","Update","Confirm","Create","Set","Use","Plan","Add","Start","Duplicate","Finish")
@Composable internal fun keyboardUp()=WindowInsets.ime.getBottom(LocalDensity.current)>0
@Composable internal fun SubmitDock(modal:Modal?){
    val selected=modal?.submits?.lastOrNull()?:return
    if(keyboardUp()){
        val button=selected.value
        Btn(button.label,icon=button.icon,enabled=button.enabled,action=button.action)
        Gap(6)
    }
}
@Composable fun Wide(s:String,icon:String="",primary:Boolean=true,enabled:Boolean=true,action:()->Unit){
    val modal=LocalSheet.current
    if(modal!=null && primary && submitLabel(s)){
        val submit=rememberUpdatedState(FormSubmit(s,icon,enabled,action))
        DisposableEffect(modal){
            modal.submits.add(submit)
            onDispose {modal.submits.remove(submit)}
        }
        if(keyboardUp() && modal.submits.lastOrNull()===submit)return
    }
    Gap(12);Btn(s,icon=icon,primary=primary,enabled=enabled,action=action);Gap(4)
}
@Composable fun Chip(s:String,on:Boolean=false,small:Boolean=false,action:()->Unit){
    Box(Modifier.heightIn(min=if(small)39.dp else 44.dp).clip(CircleShape).background(if(on)theme.accent else theme.chip)
        .clickable(onClick=action).padding(if(small)8.dp else 14.dp,if(small)5.dp else 9.dp),contentAlignment=Alignment.Center){
        Txt(s,if(small)12 else 14,color=if(on)Dark else Ink)
    }
}
@Composable fun Flex(modifier:Modifier=Modifier,content:@Composable RowScope.()->Unit)=
    Row(modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically,content=content)
@Composable fun PairRow(content:@Composable RowScope.()->Unit)=Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp),content=content)
@Composable fun H(s:String,modifier:Modifier=Modifier,size:Int=20)=Txt(s,size,true,modifier=modifier,spacing=-size*.04f,line=size*1.25f)
@Composable fun Eyebrow(s:String)=Txt(s.uppercase(),12,true,theme.accent,spacing=1.4f)
@Composable fun Heading(s:String,sub:String,right:@Composable ()->Unit={}){
    Flex(Modifier.padding(top=22.dp,bottom=17.dp)){
        Column(Modifier.weight(1f)){Eyebrow(sub);Gap(8);Txt(s,27,true,spacing=-1.48f,line=34f)}
        right()
    }
}
@Composable fun Panel(title:String="",pad:Int=16,right:@Composable ()->Unit={},content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxWidth().background(theme.panel,shape).border(1.dp,theme.line,shape).padding((pad+1).dp)){
        if(title.isNotEmpty()){Flex { H(title);right() };Gap(16)}
        content()
    }
}
@Composable fun Note(s:String)=Txt(s,14,color=Sub,modifier=Modifier.padding(vertical=12.dp),line=21.8f)
@Composable fun Empty(s:String)=Txt(s,16,color=Sub,modifier=Modifier.fillMaxWidth().padding(vertical=32.dp),align=TextAlign.Center)
@Composable fun Detail(label:String,value:Any,compact:Boolean=false){
    Flex(Modifier.padding(vertical=if(compact)3.dp else 6.dp)){
        Txt(label,14,color=Sub,modifier=Modifier.weight(1f));Space(10)
        Txt(value.toString(),14,true,modifier=Modifier.weight(1.15f),align=TextAlign.End)
    }
}
@Composable fun Entry(icon:String,name:String,sub:String="",end:String="ChevronRight",first:Boolean=false,action:()->Unit){
    if(!first)Divider()
    Row(Modifier.fillMaxWidth().heightIn(min=64.dp).clickable(role=Role.Button,onClickLabel=localized(when(end){
        "Pencil"->"Edit $name"
        "Trash2"->"Remove $name"
        "Plus"->"Add $name"
        else->"Open $name"
    }),onClick=action).padding(vertical=13.dp),verticalAlignment=Alignment.CenterVertically){
        Icon(icon,21);Space(10)
        Column(Modifier.weight(1f)){Txt(name,15,true);if(sub.isNotEmpty()){Gap(3);Txt(sub,14,color=Sub,line=21f)}}
        Space(10);Icon(end,17)
    }
}
@Composable fun Tabs(labels:List<String>,index:Int,compact:Boolean=false,onSelect:(Int)->Unit){
    Row(Modifier.fillMaxWidth().background(theme.panel,shape).border(1.dp,theme.line,shape).padding(if(compact)3.dp else 6.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)){
        labels.forEachIndexed { i,name->
            Box(Modifier.weight(1f).heightIn(min=if(compact)34.dp else 40.dp).clip(soft).background(if(i==index)theme.accent else Color.Transparent)
                .clickable { onSelect(i) },contentAlignment=Alignment.Center){Txt(name,13,true,if(i==index)Dark else Ink)}
        }
    }
    if(!compact)Gap(22)
}
@Composable fun Bar(value:Number,max:Number){
    Box(Modifier.fillMaxWidth().semantics {stateDescription="$value of $max"}.height(6.dp).background(theme.line,CircleShape)){
        Box(Modifier.fillMaxHeight().fillMaxWidth((value.toFloat()/max.toFloat().coerceAtLeast(1f)).coerceIn(0f,1f)).background(theme.accent,CircleShape))
    }
}
@Composable fun Ring(value:Float,size:Int=39,label:String=""){
    val accent=theme.accent
    Box(Modifier.size(size.dp).semantics {contentDescription="Progress";stateDescription="${(value*100).roundToInt()} percent"},contentAlignment=Alignment.Center){
        Canvas(Modifier.fillMaxSize().padding(2.dp)){
            drawCircle(Color(0xff33383c),style=Stroke(4.dp.toPx()))
            drawArc(accent,-90f,value*360f,false,style=Stroke(4.dp.toPx()))
        }
        Txt(label,12,true)
    }
}
@Composable fun FieldLabel(label:String){ if(label.isNotEmpty()){Txt(label,14,color=Sub);Gap(6)} }
internal fun String.whole(low:Int,high:Int,optional:Boolean=false):String? =
    if((optional && isEmpty()) || toIntOrNull() in low..high)null else "Whole number · $low–$high"
internal fun String.amount(low:Double,high:Double,optional:Boolean=false):String? =
    if((optional && isEmpty()) || (toDoubleOrNull()?:Double.NaN) in low..high)null else "Use ${low.fmt()}–${high.fmt()}"
internal fun String.timeError()=if(validClock(this))null else "Use HH:mm, e.g. 07:30"

@Composable internal fun RawInput(label:String,value:String,number:Boolean=false,hint:String="",multi:Boolean=false,password:Boolean=false,next:Boolean=false,focusOnLoad:Boolean=false,issue:String?=null,change:(String)->Unit){
    var focused by remember { mutableStateOf(false) }
    val sheet=LocalSheet.current
    FieldLabel(label)
    var field by remember {mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(value))}
    val shown=if(field.text==value)field else field.copy(text=value,selection=TextRange(value.length),composition=null)
    val focus=LocalFocusManager.current
    val requester=remember {androidx.compose.ui.focus.FocusRequester()}
    DisposableEffect(sheet){
        sheet?.fields?.add(requester)
        onDispose {sheet?.fields?.remove(requester)}
    }
    val nextField=sheet?.fields?.let {fields->fields.indexOf(requester).takeIf {it>=0}?.let {fields.getOrNull(it+1)}}
    if(focusOnLoad)LaunchedEffect(Unit){requester.requestFocus()}
    LaunchedEffect(focused){
        if(focused && number && value.isNotEmpty()){
            withFrameNanos {}
            if(focused && field.text==value)field=field.copy(selection=TextRange(0,value.length))
        }
    }
    val description=localized(label.ifBlank {hint})
    val problem=issue?.let {localized(it)}
    BasicTextField(shown,{ input->
        val it=if(number)input.text.replace(separator(),'.') else input.text
        if(!number || it.matches(Regex("[0-9]{0,6}([.,][0-9]{0,3})?"))){
            val accepted=if(number)it.replace(',','.') else it.take(if(multi)2000 else 100)
            field=input.copy(text=accepted)
            if(accepted!=value){
                if(label.isNotEmpty())sheet?.edited=true
                change(accepted)
            }
        } },
        Modifier.fillMaxWidth().focusRequester(requester).semantics {contentDescription=description;if(problem!=null)error(problem)}
            .heightIn(min=if(multi)100.dp else 47.dp).onFocusChanged {
                if(!focused && it.isFocused && number)field=shown.copy(selection=TextRange(0,value.length))
                focused=it.isFocused
            }
            .background(theme.bg,soft).border(1.dp,if(issue!=null)Red else if(focused)theme.accent else if(theme.light || theme.contrast)Sub else Color(0xff3a4148),soft).padding(13.dp),
        textStyle=TextStyle(color=Ink,fontFamily=regular,fontSize=16.sp),singleLine=!multi,cursorBrush=SolidColor(theme.accent),
        visualTransformation=if(password)androidx.compose.ui.text.input.PasswordVisualTransformation() else if(number)decimalField else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardActions=androidx.compose.foundation.text.KeyboardActions(
            onNext={
                if(nextField!=null)nextField.requestFocus()
                else if(!focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Next))focus.clearFocus()
            },
            onDone={focus.clearFocus()}),
        keyboardOptions=KeyboardOptions(keyboardType=if(password)KeyboardType.Password else if(number)KeyboardType.Decimal else KeyboardType.Text,
            imeAction=when {
                multi->androidx.compose.ui.text.input.ImeAction.Default
                nextField!=null || (sheet==null && next)->androidx.compose.ui.text.input.ImeAction.Next
                else->androidx.compose.ui.text.input.ImeAction.Done
            }),
        decorationBox={ inner->Box {if(value.isEmpty())Txt(hint,16,color=Sub,line=21f);inner()} })
    if(issue!=null)Txt(issue,13,color=Red)
}
@Composable fun Choice(label:String,value:String,options:List<String>,onSelect:(String)->Unit){
    var open by remember { mutableStateOf(false) }
    val sheet=LocalSheet.current
    FieldLabel(label)
    Box {
        Flex(Modifier.heightIn(min=47.dp).background(theme.bg,soft).border(1.dp,if(theme.light || theme.contrast)Sub else Color(0xff3a4148),soft).clickable {open=true}.padding(12.dp)){
            Txt(value,modifier=Modifier.weight(1f));Icon("ChevronDown",17)
        }
        if(open)Popup(alignment=Alignment.Center,onDismissRequest={open=false},properties=PopupProperties(focusable=true)){
            Column(Modifier.widthIn(min=170.dp,max=300.dp).heightIn(max=340.dp).clip(shape).background(theme.chip).border(1.dp,theme.line,shape).verticalScroll(rememberScrollState())){
                options.forEach { opt-> Txt(opt,15,color=if(value==opt)theme.accent else Ink,modifier=Modifier.fillMaxWidth().clickable {open=false;sheet?.edited=true;onSelect(opt)}.padding(14.dp)) }
            }
        }
    }
}
@Composable fun DateBox(value:String,label:String="Date",min:String="2000-01-01",max:String="2099-12-01",change:(String)->Unit){
    val ctx=LocalContext.current
    val sheet=LocalSheet.current
    FieldLabel(label)
    Flex(Modifier.heightIn(min=47.dp).background(theme.bg,soft).border(1.dp,if(theme.light || theme.contrast)Sub else Color(0xff3a4148),soft).clickable {
        val d=LocalDate.parse(value.ifEmpty { today() })
        val dialog=DatePickerDialog(ctx,{_,y,month,day->sheet?.edited=true;change(LocalDate.of(y,month+1,day).toString())},d.year,d.monthValue-1,d.dayOfMonth)
        fun time(s:String)=LocalDate.parse(s).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        dialog.datePicker.minDate=time(min)
        dialog.datePicker.maxDate=time(maxOf(max,min))
        dialog.show()
    }.padding(12.dp)){
        Txt(if(value=="")"Choose date" else value.date("dd/MM/yyyy"));Icon("CalendarDays",18,Ink)
    }
}
@Composable fun Tick(label:String,on:Boolean,change:(Boolean)->Unit){
    val sheet=LocalSheet.current
    val c=app
    Row(Modifier.fillMaxWidth().heightIn(min=44.dp).semantics {role=Role.Checkbox;stateDescription=if(on)"Checked" else "Unchecked"}.clickable {
        val before=c.revision
        change(!on)
        if(c.revision==before)sheet?.edited=true
    },verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.size(20.dp).background(if(on)theme.accent else theme.chip,RoundedCornerShape(4.dp)).border(1.dp,Sub,RoundedCornerShape(4.dp)),contentAlignment=Alignment.Center){if(on)Icon("Check",16,Dark)}
        Space(10);Txt(label,15)
    }
}
@Composable fun Modifier.daySwipe(action:(Int)->Unit):Modifier {
    val callback by rememberUpdatedState(action)
    return pointerInput(Unit){
        var distance=0f
        detectHorizontalDragGestures(
            onDragStart={distance=0f},onDragEnd={if(abs(distance)>65.dp.toPx())callback(if(distance<0)1 else -1)}
        ){_,dx->distance+=dx}
    }
}
