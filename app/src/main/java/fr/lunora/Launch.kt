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
import kotlin.math.sin
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.*
import androidx.compose.ui.unit.*

@Composable internal fun Logo(size:Dp) {
    Image(painterResource(R.drawable.lunora),"Lunora",Modifier.size(size).clip(RoundedCornerShape(30)))
}

@Composable internal fun Nolu(modifier:Modifier) {
    val art=ImageBitmap.imageResource(R.drawable.nolu)
    Canvas(modifier.aspectRatio(512f/808).graphicsLayer { compositingStrategy=CompositingStrategy.Offscreen }) {
        drawImage(art,srcOffset=IntOffset(1024,0),srcSize=IntSize(512,808),
            dstSize=IntSize(size.width.toInt(),size.height.toInt()))
        val fade=listOf(Color.Transparent,Color.Black,Color.Black,Color.Black,Color.Black,Color.Transparent)
        drawRect(Brush.horizontalGradient(fade),blendMode=BlendMode.DstIn)
        drawRect(Brush.verticalGradient(fade),blendMode=BlendMode.DstIn)
    }
}

internal const val INTRO_MS=1280
internal fun phase(time:Float,start:Float,end:Float):Float {
    val x=((time-start)/(end-start)).coerceIn(0f,1f)
    return x*x*(3-2*x)
}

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
    val clock=remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        clock.animateTo(INTRO_MS.toFloat(),tween(INTRO_MS,easing=LinearEasing))
        close()
    }
    BackHandler { close() }
    BoxWithConstraints(Modifier.fillMaxSize()
        .graphicsLayer { alpha=1f-phase(clock.value,1050f,INTRO_MS.toFloat()) }
        .background(Brush.radialGradient(listOf(Color(0xff214677),Color(0xff0a1735),Color(0xff070d20))))
        .clickable(onClickLabel="Passer l’animation",onClick=close),
        contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            repeat(35) { i ->
                val t=clock.value/1000f
                drawCircle(Color(0xffb8eeff), (1+i%3*.5f).dp.toPx(),
                    Offset((i*37%99)*size.width/100,(i*61%97)*size.height/100-t*(6+i%9).dp.toPx()),
                    alpha=(.32f+.25f*sin(i+t*4))*phase(t,0f,.8f))
            }
        }
        val width=minOf(maxWidth*.60f,maxHeight*.70f,300.dp)
        Canvas(Modifier.size(width).graphicsLayer { compositingStrategy=CompositingStrategy.Offscreen }) {
            val p=phase(clock.value,0f,850f)
            if(p<=0f) return@Canvas
            scale(size.width/620f,pivot=Offset.Zero) {
                translate(-313f,-278f) {
                    for(i in 1..8) drawPath(shape,Color(0x075692ff),style=Stroke(i*8f,join=StrokeJoin.Round))
                    clipPath(shape) {
                        drawImage(logo,colorFilter=tint)
                    }
                    drawPath(shape,Color(0xc0e5f4ff),style=Stroke(2.6f,join=StrokeJoin.Round))
                }
            }
            if(p<1f) {
                val edge=size.height*(1.12f*p-.06f)
                val feather=size.height*.06f
                drawRect(Brush.verticalGradient(listOf(Color.Transparent,Color(0x66c1eaff),Color.Transparent),
                    startY=edge-2f*feather,endY=edge+feather),blendMode=BlendMode.SrcAtop)
                drawRect(Brush.verticalGradient(listOf(Color.Black,Color.Transparent),
                    startY=edge-feather,endY=edge+feather),blendMode=BlendMode.DstIn)
            }
        }
    }
}
