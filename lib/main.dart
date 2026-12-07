import 'dart:convert';
import 'dart:io';
import 'package:flutter/material.dart';
import 'package:cryptography/cryptography.dart';
import 'package:http/http.dart' as http;
import 'package:google_mlkit_document_scanner/google_mlkit_document_scanner.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

const control = String.fromEnvironment('CONTROL_URL');
void main() => runApp(MaterialApp(debugShowCheckedModeBanner:false, title:'LTT Scan', theme:ThemeData(colorScheme:ColorScheme.fromSeed(seedColor:const Color(0xff102746)), useMaterial3:true), home:const Home()));
class Home extends StatefulWidget { const Home({super.key}); @override State<Home> createState()=>_HomeState(); }
class _HomeState extends State<Home> {
 final password=TextEditingController(); bool unlocked=false,busy=false,hidden=true; String message=''; String? revision;
 Future<Map<String,dynamic>> config() async {
   final uri=Uri.parse(control); if(uri.scheme!='https'||uri.host!='raw.githubusercontent.com') throw StateError('URL');
   final r=await http.get(uri.replace(queryParameters:{'t':DateTime.now().millisecondsSinceEpoch.toString()}),headers:{'Cache-Control':'no-cache'}).timeout(const Duration(seconds:15));
   if(r.statusCode!=200) throw StateError('HTTP ${r.statusCode}');
   final c=jsonDecode(r.body) as Map<String,dynamic>; if(c['enabled']!=true || c['iterations']!=600000 || c['revision'] is! String) throw StateError('Disabled'); return c;
 }
 Future<void> login() async { setState((){busy=true;message='';}); try {
   final c=await config(); final salt=base64Decode(c['salt'] as String); final expected=base64Decode(c['hash'] as String);
   final key=await Pbkdf2(macAlgorithm:Hmac.sha256(),iterations:600000,bits:256).deriveKey(secretKey:SecretKey(utf8.encode(password.text)),nonce:salt);
   final actual=await key.extractBytes(); int diff=actual.length^expected.length; if(actual.length==expected.length){for(int i=0;i<actual.length;i++){diff|=actual[i]^expected[i];}}
   if(!mounted)return; setState((){unlocked=diff==0; revision=unlocked?c['revision'] as String:null;message=unlocked?'':'Mật khẩu không chính xác.';}); if(unlocked)password.clear();
 } catch (_) {if(mounted)setState(()=>message='Không thể xác thực. Kiểm tra Internet hoặc liên hệ quản trị.');} finally {if(mounted)setState(()=>busy=false);} }
 Future<bool> verify() async {try {final c=await config(); if(c['revision']==revision)return true;}catch(_){} if(mounted)setState((){unlocked=false;revision=null;message='Cần xác thực lại quyền sử dụng.';});return false;}
 Future<void> scan() async {setState(()=>busy=true); DocumentScanner? scanner; try {if(!await verify())return;
 scanner=DocumentScanner(options:DocumentScannerOptions(documentFormats:{DocumentFormat.pdf},mode:ScannerMode.full,pageLimit:30,isGalleryImport:true));
 final result=await scanner.scanDocument(); final pdf=result.pdf; if(pdf==null||!mounted)return;
 final raw=pdf.uri; final source=raw.startsWith('file:')?File.fromUri(Uri.parse(raw)):File(raw); if(!await source.exists())throw StateError('PDF unavailable');
 final name=TextEditingController(text:'Scan_${DateTime.now().toIso8601String().replaceAll(RegExp(r'[^0-9]'),'').substring(0,14)}');
 if(!mounted)return; final chosen=await showDialog<String>(context:context,builder:(ctx)=>AlertDialog(title:Text('Lưu PDF (${pdf.pageCount} trang)'),content:TextField(controller:name,decoration:const InputDecoration(suffixText:'.pdf')),actions:[TextButton(onPressed:()=>Navigator.pop(ctx),child:const Text('Hủy')),FilledButton(onPressed:()=>Navigator.pop(ctx,name.text),child:const Text('Lưu'))])); name.dispose(); if(chosen==null)return;
 final safe=chosen.trim().replaceAll(RegExp(r'[^\p{L}\p{N} _.-]',unicode:true),'_').replaceFirst(RegExp(r'\.pdf$',caseSensitive:false),''); if(safe.isEmpty||safe=='.'||safe=='..')throw StateError('Invalid name');
 final dir=await folder(); var dest=File('${dir.path}/$safe.pdf'); if(await dest.exists())dest=File('${dir.path}/${safe}_${DateTime.now().millisecondsSinceEpoch}.pdf'); await source.copy(dest.path); if(mounted)await share(dest);
 }catch(_){if(mounted)ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content:Text('Không hoàn tất quét. Kiểm tra Google Play Services hoặc thử lại.')));}finally{try{await scanner?.close();}catch(_){} if(mounted)setState(()=>busy=false);}}
 Future<Directory> folder() async {final d=Directory('${(await getApplicationDocumentsDirectory()).path}/pdf');return d.create(recursive:true);}
 Future<void> share(File f) async {await Share.shareXFiles([XFile(f.path,mimeType:'application/pdf')]);}
 Future<void> history() async {setState(()=>busy=true);try{if(!await verify())return;final files=(await (await folder()).list().toList()).whereType<File>().toList()..sort((a,b)=>b.path.compareTo(a.path));if(!mounted)return;await showModalBottomSheet<void>(context:context,builder:(ctx)=>SafeArea(child:ListView(children:[const ListTile(title:Text('Tài liệu đã quét')),if(files.isEmpty)const ListTile(title:Text('Chưa có tài liệu')),for(final f in files)ListTile(leading:const Icon(Icons.picture_as_pdf),title:Text(f.uri.pathSegments.last),onTap:()=>share(f),trailing:IconButton(icon:const Icon(Icons.delete_outline),onPressed:()async{final ok=await showDialog<bool>(context:ctx,builder:(c)=>AlertDialog(title:const Text('Xóa tài liệu?'),actions:[TextButton(onPressed:()=>Navigator.pop(c,false),child:const Text('Hủy')),TextButton(onPressed:()=>Navigator.pop(c,true),child:const Text('Xóa'))]));if(ok==true){await f.delete();if(ctx.mounted)Navigator.pop(ctx);}}))])));}finally{if(mounted)setState(()=>busy=false);}}
 @override void dispose(){password.dispose();super.dispose();}
 @override Widget build(BuildContext context)=>Scaffold(appBar:AppBar(title:const Text('LTT Scan'),actions:[if(unlocked)IconButton(onPressed:busy?null:()=>setState((){unlocked=false;revision=null;}),icon:const Icon(Icons.lock_outline))]),body:SafeArea(child:ListView(padding:const EdgeInsets.all(24),children:[Center(child:Image.asset('assets/logo.png',width:100,height:100)),const SizedBox(height:12),const Text('Scan nhanh – Hồ sơ chuẩn',textAlign:TextAlign.center,style:TextStyle(fontSize:20,fontWeight:FontWeight.bold)),const SizedBox(height:32),if(!unlocked)...[TextField(controller:password,obscureText:hidden,decoration:InputDecoration(labelText:'Mật khẩu truy cập',border:const OutlineInputBorder(),suffixIcon:IconButton(onPressed:()=>setState(()=>hidden=!hidden),icon:Icon(hidden?Icons.visibility:Icons.visibility_off)))),const SizedBox(height:12),FilledButton(onPressed:busy?null:login,child:const Text('Mở khóa ứng dụng')),Text(message,textAlign:TextAlign.center)]else...[FilledButton.icon(onPressed:busy?null:scan,icon:const Icon(Icons.document_scanner,size:32),label:const Padding(padding:EdgeInsets.all(18),child:Text('Quét tài liệu'))),const SizedBox(height:12),OutlinedButton.icon(onPressed:busy?null:history,icon:const Icon(Icons.folder_open),label:const Text('Tài liệu đã quét')),const Text('Chọn ảnh có sẵn ngay trong màn hình quét.',textAlign:TextAlign.center)],if(busy)const LinearProgressIndicator(),const SizedBox(height:40),const Text('Phát triển bởi Lê Thanh Tùng\n0916 106 016 • Zalo 0888 158 584\ntungthanhle.cto@vnpt.vn\nPhiên bản 1.2.0',textAlign:TextAlign.center)])));
}
