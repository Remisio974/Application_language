package fr.lunora

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import kotlin.math.*

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.*
import androidx.compose.animation.core.*
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.vector.PathParser

private fun sample(path:Path):List<Offset> {
    val measure=PathMeasure().apply { setPath(path,false) }
    return List(41) { measure.getPosition(measure.length*it/40f) }
}

@Composable fun Writing(s:Study,ch:String) {
    val paths=remember(ch){s.curves.getValue(ch).map {PathParser().parsePathString(it).toPath()}}
    val guides=remember(ch){paths.map(::sample)}
    val haptic=LocalHapticFeedback.current
    val strokes=remember(ch){mutableStateListOf<List<Offset>>()}
    val current=remember(ch){mutableStateListOf<Offset>()}
    val index=strokes.size
    var strict by remember { mutableIntStateOf(s.number("accuracy",1)) }
    var info by remember {mutableStateOf("")}
    var replay by remember {mutableIntStateOf(0)}
    val animation=remember { Animatable(0f) }
    LaunchedEffect(index,replay) {
        animation.snapTo(0f)
        if(index<paths.size) animation.animateTo(1f,tween(1200,easing=LinearEasing))
    }
    val color=MaterialTheme.colorScheme.primary
    val ink=MaterialTheme.colorScheme.onSurface
    val board=MaterialTheme.colorScheme.surfaceContainer
    Sheet {
        Title("$ch · "+if(index==paths.size)"Tracé terminé" else "Trait ${index+1} sur ${paths.size}")
        Detail("Suis le trait coloré depuis le point. Le guidage compare ton geste au modèle.")
        Canvas(Modifier.widthIn(max=480.dp).fillMaxWidth().aspectRatio(1f).background(board)
            .pointerInput(ch,strict,replay) {
                awaitEachGesture {
                    val down=awaitFirstDown()
                    val step=109f/size.width
                    current.clear()
                    current.add(down.position*step)
                    down.consume()
                    var released=false
                    while(true) {
                        val change=awaitPointerEvent().changes.firstOrNull {it.id==down.id}?:break
                        if(change.isConsumed) break
                        current.add(change.position*step)
                        change.consume()
                        if(!change.pressed){released=true;break}
                    }
                    val guide=guides.getOrNull(strokes.size)
                    if(released && guide!=null) {
                        val radius=listOf(20f,13f,8f)[strict]
                        val valid=(guide.first()-current.first()).getDistance()<radius &&
                            (guide.last()-current.last()).getDistance()<radius &&
                            current.all {p->guide.any {g->(p-g).getDistance()<radius}} &&
                            guide.count {g->current.any {p->(g-p).getDistance()<radius}}>=34
                        if(valid) {
                            strokes.add(current.toList())
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            info=if(strokes.size==paths.size) {
                                s.save("written:$ch",s.today.toString());"Bravo ! Tu as suivi tous les traits."
                            } else "Bien ! Passe au trait suivant."
                        } else info="Repars du point et suis le sens du trait."
                    }
                    current.clear()
                }
            }) {
            scale(size.width/109f,pivot=Offset.Zero) {
                drawLine(ink.copy(alpha=.12f),Offset(0f,54.5f),Offset(109f,54.5f),.5f)
                drawLine(ink.copy(alpha=.12f),Offset(54.5f,0f),Offset(54.5f,109f),.5f)
                val style=Stroke(3.2f,cap=StrokeCap.Round,join=StrokeJoin.Round)
                paths.forEach { drawPath(it,ink.copy(alpha=.16f),style=style) }
                if(index<paths.size) {
                    val pm=PathMeasure().apply { setPath(paths[index],false) }
                    val part=Path()
                    pm.getSegment(0f,pm.length*animation.value,part,true)
                    drawPath(part,color,style=style)
                    drawCircle(color,2.4f,guides[index].first())
                }
                strokes.forEach {drawPoints(it,PointMode.Polygon,ink,2.4f,StrokeCap.Round)}
                drawPoints(current,PointMode.Polygon,color,2.4f,StrokeCap.Round)
            }
        }
        Text(info)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton({replay++}) {Text("Rejouer")}
            TextButton({if(strokes.isNotEmpty())strokes.removeAt(strokes.lastIndex);info=""}) {Text("Annuler")}
            TextButton({strokes.clear();info="";replay++}) {Text("Recommencer")}
        }
        Detail("Tolérance")
        Options(listOf("Large","Normale","Précise"),strict){strict=it;s.save("accuracy",it.toString())}
    }
}
