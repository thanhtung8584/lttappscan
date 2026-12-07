import 'dart:convert';
import 'dart:io';
import 'package:flutter/material.dart';
import 'package:cryptography/cryptography.dart';
import 'package:http/http.dart' as http;
import 'scanner.dart';
import 'package:flutter/foundation.dart';
import 'package:url_launcher/url_launcher.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

const control = String.fromEnvironment('CONTROL_URL');
Future<List<int>> derive(Map<String,dynamic> c) async { final key=await Pbkdf2(macAlgorithm:Hmac.sha256(),iterations:600000,bits:256).deriveKey(secretKey:SecretKey(utf8.encode(c['password'] as String)),nonce:base64Decode(c['salt'] as String)); return key.extractBytes(); }
void main() => runApp(MaterialApp(debugShowCheckedModeBanner:false, title:'LTT Scan', theme:ThemeData(colorScheme:ColorScheme.fromSeed(seedColor:const Color(0xff102746)), useMaterial3:true), home:const Home()));
class Home extends StatefulWidget { const Home({super.key}); @override State<Home> createState()=>_HomeState(); }
class _HomeState extends State<Home> {
 final password=TextEditingController(); bool unlocked=false,busy=false,hidden=true; String message=''; String? revision;
 Future<Map<String,dynamic>> config() async {
   final uri=Uri.parse(control); if(uri.scheme!='https'||uri.host!='raw.githubusercontent.com') throw StateError('URL');
   final r=await http.get(uri.replace(queryParameters:{'t':DateTime.now().millisecondsSinceEpoch.toString()}),headers:{'Cache-Control':'no-cache'}).timeout(const Duration(seconds:6));
   if(r.statusCode!=200) throw StateError('HTTP ${r.statusCode}');
   final c=jsonDecode(r.body) as Map<String,dynamic>; if(c['enabled']!=true || c['iterations']!=600000 || c['revision'] is! String) throw StateError('Disabled'); return c;
 }
 Future<void> login() async { setState((){busy=true;message='';}); try {
   final c=await config(); final expected=base64Decode(c['hash'] as String);
   final actual=await compute(derive,{'password':password.text,'salt':c['salt']}); int diff=actual.length^expected.length; if(actual.length==expected.length){for(int i=0;i<actual.length;i++){diff|=actual[i]^expected[i];}}
   if(!mounted)return; setState((){unlocked=diff==0; revision=unlocked?c['revision'] as String:null;message=unlocked?'':'Mật khẩu không chính xác.';}); if(unlocked){password.clear();checked=DateTime.now();}
 } catch (_) {if(mounted)setState(()=>message='Không thể xác thực. Kiểm tra Internet hoặc liên hệ quản trị.');} finally {if(mounted)setState(()=>busy=false);} }
 DateTime? checked;
 Future<bool> verify() async {if(checked!=null && DateTime.now().difference(checked!).inMinutes<5)return true;try {final c=await config(); if(c['revision']==revision){checked=DateTime.now();return true;}}catch(_){} if(mounted)setState((){unlocked=false;revision=null;message='Cần xác thực lại quyền sử dụng.';});return false;}
 Future<void> scan() async {setState(()=>busy=true); try {if(!await verify()||!mounted)return;
 final result=await Navigator.push<ScanResult>(context,MaterialPageRoute(builder:(_)=>const ScanPage())); if(result==null||!mounted)return;
 final source=File(result.path);
 final name=TextEditingController(text:'Scan_${DateTime.now().toIso8601String().replaceAll(RegExp(r'[^0-9]'),'').substring(0,14)}');
 if(!mounted)return; final chosen=await showDialog<String>(context:context,builder:(ctx)=>AlertDialog(title:Text('Lưu PDF (${result.count} trang)'),content:TextField(controller:name,decoration:const InputDecoration(suffixText:'.pdf')),actions:[TextButton(onPressed:()=>Navigator.pop(ctx),child:const Text('Hủy')),FilledButton(onPressed:()=>Navigator.pop(ctx,name.text),child:const Text('Lưu'))])); name.dispose(); if(chosen==null)return;
 final safe=chosen.trim().replaceAll(RegExp(r'[^\p{L}\p{N} _.-]',unicode:true),'_').replaceFirst(RegExp(r'\.pdf$',caseSensitive:false),''); if(safe.isEmpty||safe=='.'||safe=='..')throw StateError('Invalid name');
 final dir=await folder(); var dest=File('${dir.path}/$safe.pdf'); if(await dest.exists())dest=File('${dir.path}/${safe}_${DateTime.now().millisecondsSinceEpoch}.pdf'); await source.copy(dest.path); await source.delete(); if(mounted)await share(dest);
 }catch(_){if(mounted)ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content:Text('Không hoàn tất quét. Vui lòng thử lại.')));}finally{if(mounted)setState(()=>busy=false);}}
 Future<Directory> folder() async {final d=Directory('${(await getApplicationDocumentsDirectory()).path}/pdf');return d.create(recursive:true);}
 Future<void> share(File f) async {await Share.shareXFiles([XFile(f.path,mimeType:'application/pdf')]);}
 Future<void> history() async {setState(()=>busy=true);try{if(!await verify())return;final files=(await (await folder()).list().toList()).whereType<File>().toList()..sort((a,b)=>b.path.compareTo(a.path));if(!mounted)return;await showModalBottomSheet<void>(context:context,builder:(ctx)=>SafeArea(child:ListView(children:[const ListTile(title:Text('Tài liệu đã quét')),if(files.isEmpty)const ListTile(title:Text('Chưa có tài liệu')),for(final f in files)ListTile(leading:const Icon(Icons.picture_as_pdf),title:Text(f.uri.pathSegments.last),onTap:()=>share(f),trailing:IconButton(icon:const Icon(Icons.delete_outline),onPressed:()async{final ok=await showDialog<bool>(context:ctx,builder:(c)=>AlertDialog(title:const Text('Xóa tài liệu?'),actions:[TextButton(onPressed:()=>Navigator.pop(c,false),child:const Text('Hủy')),TextButton(onPressed:()=>Navigator.pop(c,true),child:const Text('Xóa'))]));if(ok==true){await f.delete();if(ctx.mounted)Navigator.pop(ctx);}}))])));}finally{if(mounted)setState(()=>busy=false);}}
 @override void initState(){super.initState(); WidgetsBinding.instance.addPostFrameCallback((_)=>checkUpdate());}
 Future<void> checkUpdate() async {try{final u=Uri.parse(control); final parts=u.pathSegments; if(parts.length<2)return; final r=await http.get(Uri.https('api.github.com','/repos/${parts[0]}/${parts[1]}/releases/latest')).timeout(const Duration(seconds:5)); if(r.statusCode!=200)return; final j=jsonDecode(r.body); final tag=(j['tag_name'] as String).replaceFirst('v',''); final v=tag.split('.').map(int.parse).toList(); if(v.length!=3||v[0]*1000000+v[1]*1000+v[2]<=1003000||!mounted)return; final url=Uri.https('github.com','/${parts[0]}/${parts[1]}/releases/latest'); final ok=await showDialog<bool>(context:context,builder:(c)=>AlertDialog(title:const Text('Có bản cập nhật mới'),content:const Text('Tải bản cập nhật LTT Scan từ GitHub.'),actions:[TextButton(onPressed:()=>Navigator.pop(c,false),child:const Text('Để sau')),FilledButton(onPressed:()=>Navigator.pop(c,true),child:const Text('Cập nhật ngay'))])); if(ok==true)await launchUrl(url,mode:LaunchMode.externalApplication);}catch(_){} }
 @override void dispose(){password.dispose();super.dispose();}
 @override Widget build(BuildContext context)=>Scaffold(appBar:AppBar(title:const Text('LTT Scan'),actions:[if(unlocked)IconButton(onPressed:busy?null:()=>setState((){unlocked=false;revision=null;checked=null;}),icon:const Icon(Icons.lock_outline))]),body:SafeArea(child:ListView(padding:const EdgeInsets.all(24),children:[Center(child:Image.asset('assets/logo.png',width:112,height:112)),const SizedBox(height:12),const Text('Scan nhanh – Hồ sơ chuẩn',textAlign:TextAlign.center,style:TextStyle(fontSize:20,fontWeight:FontWeight.bold)),const SizedBox(height:32),if(!unlocked)...[TextField(controller:password,obscureText:hidden,decoration:InputDecoration(labelText:'Mật khẩu truy cập',border:const OutlineInputBorder(),suffixIcon:IconButton(onPressed:()=>setState(()=>hidden=!hidden),icon:Icon(hidden?Icons.visibility:Icons.visibility_off)))),const SizedBox(height:12),FilledButton(onPressed:busy?null:login,child:const Text('Mở khóa ứng dụng')),Text(message,textAlign:TextAlign.center)]else...[FilledButton.icon(onPressed:busy?null:scan,icon:const Icon(Icons.document_scanner,size:32),label:const Padding(padding:EdgeInsets.all(18),child:Text('Quét tài liệu'))),const SizedBox(height:12),OutlinedButton.icon(onPressed:busy?null:history,icon:const Icon(Icons.folder_open),label:const Text('Tài liệu đã quét')),const Text('Chụp liên tiếp • PDF màu tối ưu',textAlign:TextAlign.center)],if(busy)const LinearProgressIndicator(),const SizedBox(height:40),const Text('Phát triển bởi Lê Thanh Tùng\n0916 106 016 • Zalo 0888 158 584',textAlign:TextAlign.center)])));
}
