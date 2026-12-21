package fr.lunora

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.*
import androidx.compose.ui.unit.*

@Composable internal fun Logo(size:Dp) {
    Image(painterResource(R.drawable.lunora),"Lunora",Modifier.size(size).clip(RoundedCornerShape(30)))
}

@Composable internal fun Nolu(modifier:Modifier) {
    Image(
        painterResource(R.drawable.nolu),
        contentDescription="Nolu, le nuage lunaire",
        modifier=modifier.aspectRatio(1f),
        contentScale=ContentScale.Fit
    )
}

internal const val INTRO_MS=3200
internal const val REVEAL_END_MS=1400
internal const val FADE_START_MS=2400
internal fun phase(time:Float,start:Float,end:Float):Float {
    val x=((time-start)/(end-start)).coerceIn(0f,1f)
    return x*x*(3-2*x)
}

internal fun moonOpacity(time:Float)=phase(time,0f,REVEAL_END_MS.toFloat())
internal fun moonScale(time:Float)=.88f+.12f*moonOpacity(time)
internal fun introOpacity(time:Float)=1f-phase(time,FADE_START_MS.toFloat(),INTRO_MS.toFloat())

// The same crescent and speech tail as the launcher icon, in its 1254 px coordinates.
private const val MOON_PATH="M777 339 C623 261 377 367 377 574 C377 654 419 730 489 773 Q485 823 444 865 Q513 850 558 804 C687 842 840 756 869 630 C780 769 586 734 537 596 C485 449 635 322 777 339 Z"

@Composable internal fun Launch(close:()->Unit) {
    val logo=ImageBitmap.imageResource(R.drawable.lunora)
    val shape=remember { PathParser().parsePathString(MOON_PATH).toPath() }
    val tint=remember { ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        .45f,.42f,.13f,0f,0f,
        .09f,.83f,.08f,0f,0f,
        0f,.05f,.95f,0f,0f,
        0f,0f,0f,1f,0f))) }
    val background=remember {
        Brush.radialGradient(listOf(Color(0xff214677),Color(0xff0a1735),Color(0xff070d20)))
    }
    val clock=remember { Animatable(0f) }
    val onClose by rememberUpdatedState(close)
    LaunchedEffect(Unit) {
        clock.animateTo(INTRO_MS.toFloat(),tween(INTRO_MS,easing=LinearEasing))
        onClose()
    }
    BackHandler { onClose() }
    BoxWithConstraints(Modifier.fillMaxSize()
        .graphicsLayer { alpha=introOpacity(clock.value) }
        .background(background)
        .clickable(onClickLabel="Passer l’animation",onClick={onClose()}),
        contentAlignment=Alignment.Center) {
        // Keep the original blue-night atmosphere, with a still, sparse field.
        // Opacity and transforms are read in graphicsLayer, not in composition.
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha=moonOpacity(clock.value) }) {
            repeat(24) { i ->
                drawCircle(Color(0xffb8eeff), (1+i%3*.4f).dp.toPx(),
                    Offset((i*37%99)*size.width/100,(i*61%97)*size.height/100),
                    alpha=.14f+(i%4)*.06f)
            }
        }
        val width=minOf(maxWidth*.60f,maxHeight*.70f,300.dp)
        Canvas(Modifier.size(width).graphicsLayer {
            val t=clock.value
            val progress=moonOpacity(t)
            alpha=progress
            scaleX=moonScale(t)
            scaleY=scaleX
            translationY=(1f-progress)*14.dp.toPx()
        }) {
            // The crescent is static art, so each frame only changes layer properties.
            scale(size.width/620f,pivot=Offset.Zero) {
                translate(-313f,-278f) {
                    for(i in 1..8) drawPath(shape,Color(0x075692ff),style=Stroke(i*8f,join=StrokeJoin.Round))
                    clipPath(shape) { drawImage(logo,colorFilter=tint) }
                    drawPath(shape,Color(0xc0e5f4ff),style=Stroke(2.6f,join=StrokeJoin.Round))
                }
            }
        }
    }
}
