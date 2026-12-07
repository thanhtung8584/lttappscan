package vn.ltt.ltt_scan

import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import android.graphics.BitmapFactory
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import org.opencv.android.OpenCVLoader
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import org.opencv.imgcodecs.Imgcodecs
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.*

class MainActivity: FlutterActivity() {
 private val worker=Executors.newSingleThreadExecutor()
 private val live=Executors.newSingleThreadExecutor()
 override fun configureFlutterEngine(engine: FlutterEngine) {
  super.configureFlutterEngine(engine)
  val ready=OpenCVLoader.initLocal()
  MethodChannel(engine.dartExecutor.binaryMessenger,"ltt/scan").setMethodCallHandler { call,result ->
   val executor=if(call.method=="live") live else worker
   executor.execute { try {
    val a=call.arguments as Map<*,*>
    fun str(k:String)=a[k] as String
    fun num(k:String)=(a[k] as Number).toInt()
    val out:Any?=when(call.method){
     "live" -> { check(ready); val w=num("w"); val h=num("h"); val stride=num("stride"); val bytes=a["bytes"] as ByteArray; val packed=ByteArray(w*h); for(y in 0 until h) System.arraycopy(bytes,y*stride,packed,y*w,w); val gray=Mat(h,w,CvType.CV_8UC1); try{gray.put(0,0,packed); detect(gray)}finally{gray.release()} }
     "detect" -> {check(ready); val src=Imgcodecs.imread(str("src")); try{detect(src)}finally{src.release()} }
     "process" -> {check(ready); process(str("src"),str("dest"),(a["q"] as List<*>).map{(it as Number).toDouble()},num("rotation"),str("filter")); str("dest")}
     "publish" -> publish(str("src"),str("name"),a["uri"] as? String)
     "delete" -> { val uri=android.net.Uri.parse(str("uri")); if(uri.scheme=="file") File(uri.path!!).delete() else contentResolver.delete(uri,null,null); true }
     else -> throw IllegalArgumentException("Unknown method")
    }; runOnUiThread{result.success(out)}
   }catch(e:Throwable){runOnUiThread{result.error("SCAN",e.message,null)}} }
  }
 }
 private fun detect(src:Mat):List<Double>? {
  if(src.empty())return null
  val gray=Mat(); val small=Mat(); val edge=Mat(); val hierarchy=Mat(); val kernel=Imgproc.getStructuringElement(Imgproc.MORPH_RECT,Size(5.0,5.0)); val contours=ArrayList<MatOfPoint>()
  try {
   if(src.channels()==1)src.copyTo(gray) else Imgproc.cvtColor(src,gray,Imgproc.COLOR_BGR2GRAY)
   val scale=min(1.0,640.0/max(gray.cols(),gray.rows())); Imgproc.resize(gray,small,Size(),scale,scale,Imgproc.INTER_AREA)
   Imgproc.GaussianBlur(small,small,Size(5.0,5.0),0.0); Imgproc.Canny(small,edge,35.0,110.0); Imgproc.morphologyEx(edge,edge,Imgproc.MORPH_CLOSE,kernel)
   Imgproc.findContours(edge,contours,hierarchy,Imgproc.RETR_LIST,Imgproc.CHAIN_APPROX_SIMPLE)
   val area=small.cols().toDouble()*small.rows(); var best=0.0; var answer:List<Double>?=null
   for(c in contours){ val curve=MatOfPoint2f(*c.toArray()); val approx=MatOfPoint2f(); try {
    Imgproc.approxPolyDP(curve,approx,0.025*Imgproc.arcLength(curve,true),true); val p=approx.toArray(); if(p.size!=4)continue
    val poly=MatOfPoint(*p); val ar=abs(Imgproc.contourArea(poly)); val convex=Imgproc.isContourConvex(poly); poly.release(); if(!convex||ar<area*.18||ar>area*.97||ar<=best)continue
    val center=Point(p.map{it.x}.average(),p.map{it.y}.average()); val ordered=p.sortedBy{atan2(it.y-center.y,it.x-center.x)}; val start=ordered.indices.minByOrNull{ordered[it].x+ordered[it].y}!!; val q=(0..3).map{ordered[(start+it)%4]}; if(q.indices.any{i-> hypot(q[i].x-q[(i+1)%4].x,q[i].y-q[(i+1)%4].y)<35})continue
    best=ar; answer=q.flatMap{listOf(it.x/(small.cols()-1),it.y/(small.rows()-1))}
   }finally{curve.release();approx.release()} }; return answer
  }finally{contours.forEach{it.release()};gray.release();small.release();edge.release();hierarchy.release();kernel.release()}
 }
 private fun process(srcPath:String,dest:String,q:List<Double>,rotation:Int,filter:String){
  val src=Imgcodecs.imread(srcPath); check(!src.empty()); val out=Mat(); val rotated=Mat(); val gray=Mat(); val bg=Mat(); val enhanced=Mat(); val blur=Mat(); val mask=Mat(); val channels=ArrayList<Mat>(); val params=MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY,85)
  try{
   val p=(0..3).map{Point(q[it*2]*(src.cols()-1),q[it*2+1]*(src.rows()-1))}; fun d(i:Int,j:Int)=hypot(p[i].x-p[j].x,p[i].y-p[j].y)
   val ww=max(d(0,1),d(2,3)); val hh=max(d(0,3),d(1,2)); check(ww>30&&hh>30); val scale=min(1.0,2339.0/max(ww,hh)); val w=(ww*scale).roundToInt(); val h=(hh*scale).roundToInt()
   val from=MatOfPoint2f(*p.toTypedArray()); val to=MatOfPoint2f(Point(0.0,0.0),Point(w-1.0,0.0),Point(w-1.0,h-1.0),Point(0.0,h-1.0)); val matrix=Imgproc.getPerspectiveTransform(from,to); try{Imgproc.warpPerspective(src,out,matrix,Size(w.toDouble(),h.toDouble()),Imgproc.INTER_CUBIC)}finally{from.release();to.release();matrix.release()}
   if(filter!="original"){
    Imgproc.cvtColor(out,gray,Imgproc.COLOR_BGR2GRAY); val k=Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE,Size(31.0,31.0)); try{Imgproc.morphologyEx(gray,bg,Imgproc.MORPH_CLOSE,k)}finally{k.release()}; Imgproc.GaussianBlur(bg,bg,Size(31.0,31.0),0.0)
    if(filter=="bw"){Imgproc.adaptiveThreshold(gray,out,255.0,Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,Imgproc.THRESH_BINARY,35,12.0)}else{
     // Local illumination gain shared across RGB, preserving hue of colored ink.
     val pixels=ByteArray(out.rows()*out.cols()*3); val light=ByteArray(bg.rows()*bg.cols()); out.get(0,0,pixels); bg.get(0,0,light)
     for(i in light.indices){val base=(light[i].toInt() and 255).coerceAtLeast(85); val gain=(245.0/base).coerceIn(0.95,2.1); val j=i*3; val b=pixels[j].toInt() and 255; val g=pixels[j+1].toInt() and 255; val r=pixels[j+2].toInt() and 255; val chroma=max(r,max(g,b))-min(r,min(g,b)); val f=if(chroma>30) min(gain,1.25) else gain; for(t in 0..2)pixels[j+t]=(((pixels[j+t].toInt() and 255)*f).roundToInt().coerceIn(0,255)).toByte()}; out.put(0,0,pixels)
     Imgproc.GaussianBlur(out,blur,Size(0.0,0.0),0.8); Core.addWeighted(out,1.18,blur,-0.18,0.0,out)
    }
   }
   when((rotation%4+4)%4){1->Core.rotate(out,rotated,Core.ROTATE_90_CLOCKWISE);2->Core.rotate(out,rotated,Core.ROTATE_180);3->Core.rotate(out,rotated,Core.ROTATE_90_COUNTERCLOCKWISE);else->out.copyTo(rotated)}
   check(Imgcodecs.imwrite(dest,rotated,params))
  }finally{listOf(src,out,rotated,gray,bg,enhanced,blur,mask,params).forEach{it.release()};channels.forEach{it.release()}}
 }
 private fun publish(src:String,name:String,existing:String?):String {
  if(Build.VERSION.SDK_INT>=29){val uri=existing?.let{android.net.Uri.parse(it)}?:contentResolver.insert(MediaStore.Files.getContentUri("external"),ContentValues().apply{put(MediaStore.MediaColumns.DISPLAY_NAME,name);put(MediaStore.MediaColumns.MIME_TYPE,"application/pdf");put(MediaStore.MediaColumns.RELATIVE_PATH,"Documents/LTT Scan")})!!; contentResolver.openOutputStream(uri,"wt")!!.use{out->File(src).inputStream().use{it.copyTo(out)}};return uri.toString()}
  val dir=File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS),"LTT Scan");dir.mkdirs();val f=File(dir,name);File(src).copyTo(f,true);return android.net.Uri.fromFile(f).toString()
 }
}
