package fr.lunora

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.*

@Composable fun Reader(course: Course, vm: Library, dark:Boolean, initialSpeed:Float, close: ()->Unit) {
    var page by rememberSaveable { mutableIntStateOf(vm.page(course)) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var speed by rememberSaveable { mutableFloatStateOf(initialSpeed) }
    var loop by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var track by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val ctx=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val audio=remember { ExoPlayer.Builder(ctx).build() }
    DisposableEffect(audio,owner) {
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_STOP) audio.pause() }
        owner.lifecycle.addObserver(observer)
        audio.addListener(object:Player.Listener {
            override fun onIsPlayingChanged(isPlaying:Boolean) { playing=isPlaying }
            override fun onMediaItemTransition(mediaItem:MediaItem?,reason:Int) { track=mediaItem?.mediaId.orEmpty() }
            override fun onPlayerError(e:PlaybackException) { error="Impossible de lire cette piste." }
        })
        audio.setAudioAttributes(AudioAttributes.DEFAULT,true)
        onDispose { owner.lifecycle.removeObserver(observer); audio.release() }
    }
    LaunchedEffect(page) { vm.save(course,page) }
    val zones=course.pages[page]
    val ids=zones.flatMap { it.ids }.distinct().sorted()
    fun play(keys:List<String>) {
        if(keys.isEmpty()) return
        error=""
        audio.setMediaItems(keys.map {
            MediaItem.Builder().setMediaId(it).setUri(Uri.fromFile(course.dir.resolve("$it.mp3"))).build()
        })
        audio.setPlaybackSpeed(speed)
        audio.prepare()
        audio.play()
    }
    fun go(n:Int) {
        audio.stop()
        audio.clearMediaItems()
        track=""
        error=""
        page=n
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically) {
            TextButton(close) { Text("‹ Retour") }
            Text(course.title)
            TextButton({zoom=(zoom-.5f).coerceAtLeast(1f)},enabled=zoom>1f){ Text("−") }
            Text("${(zoom*100).toInt()} %")
            TextButton({zoom=(zoom+.5f).coerceAtMost(3f)},enabled=zoom<3f){ Text("+") }
        }
        Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center) {
            key(page) {
                val bitmap by produceState<ImageBitmap?>(null) {
                    value=withContext(Dispatchers.IO) {
                        val path=course.dir.resolve("p${page+1}.webp").path
                        val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
                        BitmapFactory.decodeFile(path,opts)
                        if(opts.outWidth in 1..3000 && opts.outHeight in 1..3000)
                            BitmapFactory.decodeFile(path)?.asImageBitmap() else null
                    }
                    if(value==null) error="Page illisible."
                }
                val img=bitmap
                if(img!=null) Page(img,zoom,zones,track,dark,::play)
                else if(error.isEmpty()) CircularProgressIndicator()
            }
        }
        if(error.isNotEmpty()) Text(error,color=MaterialTheme.colorScheme.error)
        if(ids.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                ids.forEach { id ->
                    FilterChip(track==id,{play(listOf(id))},{Text("▶ $id")})
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically) {
                TextButton({
                    if(playing) audio.pause()
                    else if(track.isEmpty() || audio.playbackState==Player.STATE_ENDED) play(listOf(track.ifEmpty { ids.first() }))
                    else audio.play()
                }) { Text(if(playing) "Pause" else "Lire") }
                TextButton({play(ids)}) { Text("Toute la page") }
                TextButton({
                    speed=when(speed){1f->1.25f;1.25f->.75f;else->1f}
                    audio.setPlaybackSpeed(speed)
                }) { Text(speed.toString().replace('.',',')+"×") }
                FilterChip(loop,{
                    loop=!loop
                    audio.repeatMode=if(loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                },{ Text("Boucle") })
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
            TextButton({go(page-1)},enabled=page>0){Text("‹ Préc.")}
            Text("${page+1} / ${course.pages.size}")
            TextButton({go(page+1)},enabled=page<course.pages.lastIndex){Text("Suiv. ›")}
        }
    }
}

@Composable private fun Page(img:ImageBitmap,zoom:Float,zones:List<Zone>,track:String,dark:Boolean,play:(List<String>)->Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width=maxWidth*zoom
        val height=width*(img.height.toFloat()/img.width)
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
            Box(Modifier.size(width,height)) {
                Image(img,null,Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds,colorFilter=if(dark) nightPaper else null)
                for(z in zones) {
                    val (x,y,r,b)=z.rect
                    val w=maxOf(25.dp,width*(r-x)+6.dp)
                    val h=maxOf(21.dp,height*(b-y)+4.dp)
                    val title=z.ids.first()+if(z.ids.size>1) " à "+z.ids.last() else ""
                    Box(Modifier.offset(width*((x+r)/2)-w/2,height*((y+b)/2)-h/2)
                        .size(w,h).clip(RoundedCornerShape(6.dp))
                        .background(if(track in z.ids) Color(0xff00684e) else MaterialTheme.colorScheme.primary)
                        .semantics { contentDescription="Écouter $title" }
                        .clickable { play(z.ids) },contentAlignment=Alignment.Center) {
                        Text(if(z.ids.size>1) "▶▶" else "▶",color=if(track in z.ids) Color.White else MaterialTheme.colorScheme.onPrimary,fontSize=11.sp,lineHeight=12.sp)
                    }
                }
            }
        }
    }
}

// Reverse luminance, keeping a portion of the chroma for diagrams and labels.
private val nightPaper = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    .20f,-.89f,-.17f,0f,233f,
    -.43f,-.26f,-.17f,0f,239f,
    -.43f,-.89f,.46f,0f,252f,
    0f,0f,0f,1f,0f
)))
