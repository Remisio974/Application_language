package fr.lunora

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.sin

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

@Composable internal fun Launch(close:()->Unit) {
    val clock=remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        clock.animateTo(2.6f,tween(2600,easing=LinearEasing))
        close()
    }
    BackHandler { close() }
    fun phase(a:Float,b:Float):Float {
        val x=((clock.value-a)/(b-a)).coerceIn(0f,1f)
        return x*x*(3-2*x)
    }
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha=1-phase(2.28f,2.6f) }
        .background(Brush.radialGradient(listOf(Color(0xff214677),Color(0xff0a1735),Color(0xff070d20))))
        .clickable(onClickLabel="Passer l’animation",onClick=close),contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            repeat(35) { i ->
                val t=clock.value
                drawCircle(Color(0xffb8eeff), (1+i%3*.5f).dp.toPx(),
                    Offset((i*37%99)*size.width/100,(i*61%97)*size.height/100-t*(6+i%9).dp.toPx()),
                    alpha=(.32f+.25f*sin(i+t*4))*phase(0f,.8f))
            }
        }
        val w=minOf(maxWidth*.58f,maxHeight*.30f,230.dp)
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Box(Modifier.graphicsLayer {
                alpha=phase(.1f,.55f)
                scaleX=.65f+.35f*phase(.1f,.85f)
                scaleY=scaleX
            }) { Logo(w*.38f) }
            Nolu(Modifier.width(w).graphicsLayer {
                alpha=phase(.55f,1.35f)
                translationY=((1-phase(.5f,1.45f))*48+5*sin(clock.value*4)).dp.toPx()
            })
            Text("Lunora",Modifier.graphicsLayer {
                alpha=phase(1.35f,1.92f)
                translationY=((1-alpha)*16).dp.toPx()
            },fontSize=42.sp,fontWeight=FontWeight.Bold,color=Color.White)
        }
    }
}
