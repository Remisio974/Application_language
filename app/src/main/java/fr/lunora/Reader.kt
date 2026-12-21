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

@Composable fun Reader(course: Course, vm: Library, dark:Boolean, initialSpeed:Float, task:Task?, close: ()->Unit) {
    val s=vm.study
    val listening=task?.takeIf {it.index==3}
    val lesson=task?.takeIf {it.index==1}
    val first=remember {
        val start=vm.page(course)
        val suggested=if(listening!=null) audioPage(course.pages,start)?:start else start
        if(task==null) start else s.number(task.key+":page",suggested).coerceIn(course.pages.indices)
    }
    val target=if(listening!=null) course.pages[first].flatMap {it.ids}.sorted().firstOrNull() else null
    var page by rememberSaveable { mutableIntStateOf(first) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var speed by rememberSaveable { mutableFloatStateOf(initialSpeed) }
    var loop by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var track by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val ctx=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val audio=remember { ExoPlayer.Builder(ctx).build() }
    fun checkpoint() {
        if(listening!=null && audio.currentMediaItem?.mediaId==target && !s.done(listening) && audio.currentPosition>0)
            s.save(listening.key+":ms",audio.currentPosition.toString())
    }
    LaunchedEffect(audio) {
        while(listening!=null) { delay(1000); if(audio.isPlaying) checkpoint() }
    }
    DisposableEffect(audio,owner) {
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_STOP) {checkpoint();audio.pause()} }
        owner.lifecycle.addObserver(observer)
        audio.addListener(object:Player.Listener {
            override fun onIsPlayingChanged(isPlaying:Boolean) { playing=isPlaying; if(!isPlaying) checkpoint() }
            override fun onMediaItemTransition(mediaItem:MediaItem?,reason:Int) { track=mediaItem?.mediaId.orEmpty() }
            override fun onPlaybackStateChanged(playbackState:Int) {
                if(playbackState==Player.STATE_ENDED && listening!=null && track==target) s.finish(listening)
            }
            override fun onPlayerError(e:PlaybackException) { error="Impossible de lire cette piste." }
        })
        audio.setAudioAttributes(AudioAttributes.DEFAULT,true)
        onDispose { checkpoint();owner.lifecycle.removeObserver(observer); audio.release() }
    }
    LaunchedEffect(page) {
        if(listening==null) vm.save(course,page)
        if(task!=null && (lesson!=null || page==first)) s.save(task.key+":page",page.toString())
    }
    LaunchedEffect(target) {
        if(target!=null && listening!=null) {
            audio.setMediaItem(MediaItem.Builder().setMediaId(target).setUri(Uri.fromFile(course.dir.resolve("$target.mp3"))).build(),
                if(s.done(listening)) 0L else s.text(listening.key+":ms").toLongOrNull()?:0L)
            audio.setPlaybackSpeed(speed)
            audio.prepare()
        }
    }
    val zones=course.pages[page]
    val ids=zones.flatMap { it.ids }.distinct().sorted()
    fun play(keys:List<String>) {
        if(keys.isEmpty()) return
        if(listening!=null && target!=null && !s.done(listening)) {
            if(target !in keys) {error="Termine d’abord la piste $target.";return}
            if(audio.playbackState!=Player.STATE_IDLE) { error="";audio.play();return }
        }
        error=""
        audio.setMediaItems(keys.map {
            MediaItem.Builder().setMediaId(it).setUri(Uri.fromFile(course.dir.resolve("$it.mp3"))).build()
        })
        audio.setPlaybackSpeed(speed)
        audio.prepare()
        audio.play()
    }
    fun go(n:Int) {
        if(lesson!=null && n>page) s.finish(lesson)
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
        val finished=remember(task,s.revision){task!=null && s.done(task)}
        if(task!=null) {
            Text(if(finished) "✓ Activité terminée" else if(target!=null) "Écoute · $target · Appuie sur Lire" else if(page==course.pages.lastIndex) "Dernière page · Termine la leçon pour valider." else "Passe à la page suivante pour valider.",
                Modifier.padding(horizontal=14.dp),color=MaterialTheme.colorScheme.primary)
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
        key(page) { Tools(vm,course,page,track) }
        if(error.isNotEmpty()) Text(error,color=MaterialTheme.colorScheme.error)
        if(ids.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                ids.filter { target==null || finished || it==target }.forEach { id ->
                    FilterChip(track==id,{play(listOf(id))},{Text("▶ $id")})
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically) {
                TextButton({
                    if(playing) audio.pause()
                    else if(track.isEmpty() || audio.playbackState==Player.STATE_ENDED) play(listOf(track.ifEmpty { ids.first() }))
                    else audio.play()
                }) { Text(if(playing) "Pause" else "Lire") }
                if(listening==null) TextButton({play(ids)}) { Text("Toute la page") }
                TextButton({
                    speed=when(speed){1f->1.25f;1.25f->.75f;else->1f}
                    audio.setPlaybackSpeed(speed)
                }) { Text(speed.toString().replace('.',',')+"×") }
                if(listening==null) FilterChip(loop,{
                    loop=!loop
                    audio.repeatMode=if(loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                },{ Text("Boucle") })
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
            TextButton({go(page-1)},enabled=listening==null && page>0){Text("‹ Préc.")}
            Text("${page+1} / ${course.pages.size}")
            if(lesson!=null && page==course.pages.lastIndex)
                TextButton({s.finish(lesson);close()}) {Text("Finir la leçon")}
            else TextButton({go(page+1)},enabled=listening==null && page<course.pages.lastIndex){Text("Suiv. ›")}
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
