package vn.ltt.ltt_scan

import android.content.ContentValues
import android.app.Activity
import android.content.Intent
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.graphics.Bitmap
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
 private var scanResult: MethodChannel.Result? = null
 private var scanDir: File? = null
 private var pickResult: MethodChannel.Result? = null
 private var pickDir: File? = null
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode==1401){val r=scanResult?:return;scanResult=null;val dir=scanDir!!
   if(resultCode!=Activity.RESULT_OK){r.success(emptyList<String>());return}
   val pages=GmsDocumentScanningResult.fromActivityResultIntent(data)?.pages
   worker.execute { try { val paths=pages.orEmpty().map { page -> val f=File(dir,java.util.UUID.randomUUID().toString()+".jpg");contentResolver.openInputStream(page.imageUri)!!.use { input -> f.outputStream().use { input.copyTo(it) } };f.absolutePath };runOnUiThread{r.success(paths)} }catch(e:Exception){runOnUiThread{r.error("SCAN",e.message,null)}} }
  }
  if(requestCode==1402){val r=pickResult?:return;pickResult=null;val dir=pickDir!!
   if(resultCode!=Activity.RESULT_OK||data==null){r.success(emptyList<String>());return}
   val uris=if(data.clipData!=null)(0 until data.clipData!!.itemCount).map{data.clipData!!.getItemAt(it).uri}else listOfNotNull(data.data)
   worker.execute{try{val paths=uris.map{u->val ext=if(contentResolver.getType(u)=="application/pdf")".pdf" else ".jpg";val f=File(dir,java.util.UUID.randomUUID().toString()+ext);contentResolver.openInputStream(u)!!.use{input->f.outputStream().use{input.copyTo(it)}};f.absolutePath};runOnUiThread{r.success(paths)}}catch(e:Exception){runOnUiThread{r.error("IMPORT",e.message,null)}}}
  }
 }
 private val worker=Executors.newSingleThreadExecutor()
 private val live=Executors.newSingleThreadExecutor()
 override fun configureFlutterEngine(engine: FlutterEngine) {
  super.configureFlutterEngine(engine)
  PDFBoxResourceLoader.init(applicationContext)
  val ready=OpenCVLoader.initLocal()
  MethodChannel(engine.dartExecutor.binaryMessenger,"ltt/scan").setMethodCallHandler { call,result ->
   if(call.method=="mlscan") { if(scanResult!=null){result.error("BUSY","Camera busy",null);return@setMethodCallHandler};scanResult=result;scanDir=File(call.argument<String>("dir")!!);val opts=GmsDocumentScannerOptions.Builder().setGalleryImportAllowed(true).setPageLimit(call.argument<Int>("limit")?:50).setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG).setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL).build();GmsDocumentScanning.getClient(opts).getStartScanIntent(this).addOnSuccessListener{sender->try{startIntentSenderForResult(sender,1401,null,0,0,0)}catch(e:Exception){scanResult=null;result.error("SCAN",e.message,null)}}.addOnFailureListener{e->scanResult=null;result.error("SCAN",e.message,null)};return@setMethodCallHandler }
   if(call.method=="pick") { if(pickResult!=null){result.error("BUSY","Import busy",null);return@setMethodCallHandler};pickResult=result;pickDir=File(call.argument<String>("dir")!!);try{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{type="*/*";addCategory(Intent.CATEGORY_OPENABLE);putExtra(Intent.EXTRA_MIME_TYPES,arrayOf("application/pdf","image/*"));putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)},1402)}catch(e:Exception){pickResult=null;result.error("IMPORT",e.message,null)};return@setMethodCallHandler }
   val executor=if(call.method=="live") live else worker
   executor.execute { try {
    val a=call.arguments as Map<*,*>
    fun str(k:String)=a[k] as String
    fun num(k:String)=(a[k] as Number).toInt()
    val out:Any?=when(call.method){
     "live" -> { check(ready); val w=num("w"); val h=num("h"); val stride=num("stride"); val bytes=a["bytes"] as ByteArray; val packed=ByteArray(w*h); for(y in 0 until h) System.arraycopy(bytes,y*stride,packed,y*w,w); val gray=Mat(h,w,CvType.CV_8UC1); try{gray.put(0,0,packed); detect(gray)}finally{gray.release()} }
     "detect" -> {check(ready); val src=Imgcodecs.imread(str("src")); try{detect(src)}finally{src.release()} }
     "process" -> {check(ready); process(str("src"),str("dest"),(a["q"] as List<*>).map{(it as Number).toDouble()},num("rotation"),str("filter")); str("dest")}
     "pdfPages" -> PDDocument.load(File(str("src"))).use{d->check(!d.isEncrypted && d.signatureDictionaries.isEmpty()){ "PDF được bảo vệ hoặc đã ký số" };d.numberOfPages}
     "thumb" -> { ParcelFileDescriptor.open(File(str("src")),ParcelFileDescriptor.MODE_READ_ONLY).use{fd->PdfRenderer(fd).use{renderer->renderer.openPage(num("index")).use{page->val w=480;val h=(w.toDouble()*page.height/page.width).toInt().coerceAtLeast(1);val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);try{b.eraseColor(android.graphics.Color.WHITE);page.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);File(str("dest")).outputStream().use{b.compress(Bitmap.CompressFormat.JPEG,85,it)}}finally{b.recycle()}}}};str("dest") }
     "export" -> { exportPdf(a["pages"] as List<*>,str("dest"),num("dpi"));str("dest") }
     "publish" -> publish(str("src"),str("name"),a["uri"] as? String)
     "delete" -> { val uri=android.net.Uri.parse(str("uri")); if(uri.scheme=="file") File(uri.path!!).delete() else contentResolver.delete(uri,null,null); true }
     else -> throw IllegalArgumentException("Unknown method")
    }; runOnUiThread{result.success(out)}
   }catch(e:Throwable){runOnUiThread{result.error("SCAN",e.message,null)}} }
  }
 }
 private fun detect(src:Mat):List<Double>? {
  if(src.empty())return null
  val gray=Mat(); val small=Mat(); val edge=Mat(); val hierarchy=Mat()
  val kernel=Imgproc.getStructuringElement(Imgproc.MORPH_RECT,Size(5.0,5.0))
  val contours=ArrayList<MatOfPoint>(); val clahe=Imgproc.createCLAHE(2.0,Size(8.0,8.0))
  try {
   if(src.channels()==1)src.copyTo(gray) else Imgproc.cvtColor(src,gray,Imgproc.COLOR_BGR2GRAY)
   val scale=min(1.0,800.0/max(gray.cols(),gray.rows())); Imgproc.resize(gray,small,Size(),scale,scale,Imgproc.INTER_AREA)
   clahe.apply(small,small); Imgproc.GaussianBlur(small,small,Size(5.0,5.0),0.0)
   val area=small.cols().toDouble()*small.rows(); var best=0.0; var answer:List<Double>?=null
   fun consider(p:Array<Point>,support:Double,penalty:Double){
    if(p.size!=4)return
    val center=Point(p.map{it.x}.average(),p.map{it.y}.average()); val ordered=p.sortedBy{atan2(it.y-center.y,it.x-center.x)}
    val start=ordered.indices.minByOrNull{ordered[it].x+ordered[it].y}!!; val q=(0..3).map{ordered[(start+it)%4]}
    if(q.any{it.x<0||it.y<0||it.x>small.cols()-1||it.y>small.rows()-1})return
    val poly=MatOfPoint(*q.toTypedArray()); val ar=abs(Imgproc.contourArea(poly)); val convex=Imgproc.isContourConvex(poly); poly.release()
    if(!convex||ar<area*.08||ar>area*.96||support/ar<.72||support/ar>1.18)return
    if(q.indices.any{i->hypot(q[i].x-q[(i+1)%4].x,q[i].y-q[(i+1)%4].y)<min(small.cols(),small.rows())*.08})return
    val score=ar*penalty*min(1.0,support/ar); if(score<=best)return
    best=score; answer=q.flatMap{listOf(it.x/(small.cols()-1),it.y/(small.rows()-1))}
   }
   for(pass in 0..2){
    if(pass==2)Imgproc.threshold(small,edge,0.0,255.0,Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU)
    else Imgproc.Canny(small,edge,if(pass==0)25.0 else 12.0,if(pass==0)85.0 else 45.0)
    Imgproc.morphologyEx(edge,edge,Imgproc.MORPH_CLOSE,kernel)
    Imgproc.findContours(edge,contours,hierarchy,Imgproc.RETR_LIST,Imgproc.CHAIN_APPROX_SIMPLE)
    for(c in contours.sortedByDescending{abs(Imgproc.contourArea(it))}.take(20)){
     val support=abs(Imgproc.contourArea(c)); if(support<area*.06||support>area*.96)continue
     val curve=MatOfPoint2f(*c.toArray()); val approx=MatOfPoint2f(); val hull=MatOfInt(); var hullCurve:MatOfPoint2f?=null
     try{
      Imgproc.convexHull(c,hull); val cp=c.toArray(); val hc=MatOfPoint2f(*hull.toArray().map{cp[it]}.toTypedArray()); hullCurve=hc
      for(eps in listOf(.015,.025,.035,.045,.055)){
       Imgproc.approxPolyDP(hc,approx,eps*Imgproc.arcLength(hc,true),true); val p=approx.toArray()
       if(p.size==4)consider(p,support,1.0-eps)
       // Recover a clipped corner by intersecting the two adjacent long edges.
       if(p.size==5){for(i in p.indices){
        val a=p[(i+4)%5]; val b=p[i]; val c1=p[(i+1)%5]; val d=p[(i+2)%5]
        val u=Point(b.x-a.x,b.y-a.y); val v=Point(d.x-c1.x,d.y-c1.y)
        val den=u.x*v.y-u.y*v.x; if(abs(den)<1e-6)continue
        val t=((c1.x-a.x)*v.y-(c1.y-a.y)*v.x)/den; val x=Point(a.x+t*u.x,a.y+t*u.y)
        if(t<1.0||hypot(x.x-b.x,x.y-b.y)>hypot(u.x,u.y)*.65||hypot(x.x-c1.x,x.y-c1.y)>hypot(v.x,v.y)*.65)continue
        consider(arrayOf(x,d,p[(i+3)%5],a),support,.90)
       }}
      }
      val rect=Imgproc.minAreaRect(hc); val box=Array(4){Point()}; rect.points(box); consider(box,support,.72)
     }finally{curve.release();approx.release();hull.release();hullCurve?.release()}
    }
    contours.forEach{it.release()}; contours.clear()
   }
   return answer
  }finally{contours.forEach{it.release()};gray.release();small.release();edge.release();hierarchy.release();kernel.release();clahe.collectGarbage()}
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
 private fun exportPdf(items:List<*>,dest:String,dpi:Int){
  val tmp=File(dest+".tmp");try{PDDocument().use{out->val sources=mutableMapOf<String,PDDocument>();try{for(item in items){val p=item as Map<*,*>;val src=p["src"] as String;val index=(p["pdfIndex"] as? Number)?.toInt();val rotation=(p["rotation"] as Number).toInt();if(index!=null){val d=sources.getOrPut(src){PDDocument.load(File(src))};check(!d.isEncrypted&&d.signatureDictionaries.isEmpty());val original=d.getPage(index);val page=out.importPage(original);page.rotation=((original.rotation+rotation*90)%360+360)%360;page.resources=original.resources}else{val f=File(p["dest"] as String);val path=if(f.isFile)f.absolutePath else src;val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeFile(path,bounds);check(bounds.outWidth>0&&bounds.outHeight>0);val limit=(11.69*dpi).roundToInt();var sample=1;while(max(bounds.outWidth,bounds.outHeight)/sample>limit*2)sample*=2;val b=BitmapFactory.decodeFile(path,BitmapFactory.Options().apply{inSampleSize=sample})?:error("Ảnh lỗi");try{val scale=min(1.0,limit.toDouble()/max(b.width,b.height));val scaled=Bitmap.createScaledBitmap(b,(b.width*scale).roundToInt().coerceAtLeast(1),(b.height*scale).roundToInt().coerceAtLeast(1),true);try{val image=JPEGFactory.createFromImage(out,scaled,when(dpi){150->.72f;300->.88f;else->.80f});val box=if(scaled.width>scaled.height)PDRectangle(PDRectangle.A4.height,PDRectangle.A4.width)else PDRectangle.A4;val page=PDPage(box);out.addPage(page);val ratio=min((box.width-10)/scaled.width,(box.height-10)/scaled.height);val w=scaled.width*ratio;val h=scaled.height*ratio;PDPageContentStream(out,page).use{it.drawImage(image,(box.width-w)/2,(box.height-h)/2,w,h)}}finally{if(scaled!==b)scaled.recycle()}}finally{b.recycle()}}};out.save(tmp)}finally{sources.values.forEach{it.close()}}};check(tmp.renameTo(File(dest))){"Không thể ghi PDF"}}finally{tmp.delete()}
 }
 private fun publish(src:String,name:String,existing:String?):String {
  if(Build.VERSION.SDK_INT>=29){val uri=contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,ContentValues().apply{put(MediaStore.MediaColumns.DISPLAY_NAME,name);put(MediaStore.MediaColumns.MIME_TYPE,"application/pdf");put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/LTT Scan");put(MediaStore.MediaColumns.IS_PENDING,1)})!!;try{contentResolver.openOutputStream(uri,"w")!!.use{out->File(src).inputStream().use{it.copyTo(out)}};contentResolver.update(uri,ContentValues().apply{put(MediaStore.MediaColumns.IS_PENDING,0)},null,null);return uri.toString()}catch(e:Exception){contentResolver.delete(uri,null,null);throw e}}
  val dir=File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS),"LTT Scan");dir.mkdirs();val f=File(dir,name);File(src).copyTo(f,true);return android.net.Uri.fromFile(f).toString()
 }
}
