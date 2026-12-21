package fr.lunora

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.*
import androidx.compose.ui.unit.*

@Composable internal fun Logo(size:Dp) {
    Image(painterResource(R.drawable.lunora),"Lunora",Modifier.size(size).background(Color(0xff0d172c),androidx.compose.foundation.shape.RoundedCornerShape(10.dp)),contentScale=ContentScale.Fit)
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

@Composable internal fun Launch(close:()->Unit) {
    val clock=remember { Animatable(0f) }
    val onClose by rememberUpdatedState(close)
    val background=remember {
        Brush.radialGradient(listOf(Color(0xff243b5c),Color(0xff14263f),Color(0xff0d172c)))
    }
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
        Image(painterResource(R.drawable.jardin),null,
            Modifier.fillMaxWidth().height(maxHeight*.52f).align(Alignment.BottomCenter)
                .graphicsLayer { alpha=.65f*moonOpacity(clock.value) },
            contentScale=ContentScale.FillBounds)
        val width=minOf(maxWidth*.65f,maxHeight*.55f,300.dp)
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.lunora),null,Modifier.size(width).graphicsLayer {
                val t=clock.value
                val progress=moonOpacity(t)
                alpha=progress
                scaleX=moonScale(t)
                scaleY=scaleX
                translationY=(1f-progress)*14.dp.toPx()
            },contentScale=ContentScale.Fit)
            androidx.compose.material3.Text("Lunora",Modifier.graphicsLayer {
                alpha=phase(clock.value,550f,REVEAL_END_MS.toFloat())
            },fontSize=30.sp,letterSpacing=3.sp,color=Color(0xfff3ebdd))
        }
    }
}
