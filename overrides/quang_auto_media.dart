import 'dart:convert';
import 'package:flutter/services.dart';
import 'package:audio_service/audio_service.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:http/http.dart' as http;
import '../screens/quang_vtv_source.dart';

/// Uses the same public-only catalog exported for the projection screen.
Future<List<MediaItem>> quangAutoMediaItems({http.Client? client}) async {
  final prefs = await SharedPreferences.getInstance();
  await prefs.reload();
  // AA may start this service before any phone Activity has ever opened.
  // An explicitly saved empty list is respected; only an absent catalog bootstraps.
  if (!prefs.containsKey('quangtv_auto_channels')) {
    final transport = client ?? http.Client();
    try {
      final response = await transport.get(Uri.parse(QuangVtvSource.fallbackPlaylist))
          .timeout(const Duration(seconds: 7));
      if (response.statusCode == 200 && response.body.length <= 6000000) {
        final entries = <Map<String, String>>[];
        String title = '';
        for (final raw in response.body.split(RegExp(r'\r?\n'))) {
          final line = raw.trim();
          if (line.startsWith('#EXTINF:')) {
            title = line.contains(',') ? line.substring(line.indexOf(',') + 1).trim() : '';
          } else if (line.isNotEmpty && !line.startsWith('#')) {
            final uri = Uri.tryParse(line);
            if (title.isNotEmpty && uri != null && ['https', 'http'].contains(uri.scheme) && uri.host.isNotEmpty) {
              entries.add({'name': title, 'url': line});
            }
            title = '';
          }
        }
        if (entries.isNotEmpty) await prefs.setString('quangtv_auto_channels', jsonEncode(entries));
      }
    } catch (_) { /* A network failure must leave the catalog retryable. */ }
    finally { if (client == null) transport.close(); }
  }
  try {
    final entries = jsonDecode(prefs.getString('quangtv_auto_channels') ?? '[]') as List;
    final items = <String, MediaItem>{};
    for (final entry in entries) {
      if (entry is! Map) continue;
      final id = entry['url'];
      final title = entry['name'];
      if (id is! String || title is! String || title.trim().isEmpty) continue;
      final uri = Uri.tryParse(id);
      if (uri == null || !['https', 'http'].contains(uri.scheme) || uri.host.isEmpty) continue;
      items[id] = MediaItem(id: id, title: title, album: 'QuangTV Auto', playable: true);
    }
    final ordered = items.values.toList();
    int vtvNumber(MediaItem item) {
      if (QuangVtvSource.channelId(item.title) == null) return 100000;
      return int.tryParse(RegExp(r'^VTV\s*(\d+)', caseSensitive: false)
          .firstMatch(item.title.trim())?.group(1) ?? '') ?? 99999;
    }
    ordered.sort((a, b) {
      final group = vtvNumber(a).compareTo(vtvNumber(b));
      if (group != 0) return group;
      final title = a.title.toLowerCase().compareTo(b.title.toLowerCase());
      return title != 0 ? title : a.id.compareTo(b.id);
    });
    return ordered;
  } catch (_) {
    return [];
  }
}

/// Renew VTV's anonymous source for every play; never reuse expired signed URLs.
Future<List<String>> quangAutoPlaybackSources(MediaItem item, {http.Client? client}) async {
  if (QuangVtvSource.channelId(item.title) != null) {
    try {
      final fresh = await QuangVtvSource.resolve(item.title, client: client);
      if (fresh.isNotEmpty) return [...fresh, item.id];
    } catch (_) { /* Keep the public playlist URL as a last fallback. */ }
  }
  return [item.id];
}

Map<String, String> quangAutoPlaybackHeaders(MediaItem item) =>
    item.id.startsWith('tube:') ? const {'User-Agent':'Mozilla/5.0','Referer':'https://www.youtube.com/'} :
    QuangVtvSource.channelId(item.title) == null ? const {} : QuangVtvSource.headers;

/// AA can request a single item's metadata separately from starting playback.
/// Resolve from the same public catalog; never authorize an arbitrary URL.
Future<MediaItem?> quangAutoMediaItem(String mediaId, {http.Client? client}) async {
  final items = await quangAutoMediaItems(client: client);
  for (final item in items) {
    if (item.id == mediaId) return item;
  }
  return null;
}

const _autoBridge = MethodChannel('quangtv/auto_audio');
const _may = 'https://may-viet-web-proxy.daquang.workers.dev';
const _mayHeaders = {'User-Agent':'Mozilla/5.0','Origin':_may,'Referer':'$_may/iptv'};
final _autoLibrary = <String,MediaItem>{};
final _autoSiblings = <String,List<MediaItem>>{};
String? quangAutoTubeId(String raw) {
  final uri=Uri.tryParse(raw);if(uri==null||uri.scheme!='https'||uri.userInfo.isNotEmpty)return null;
  final host=uri.host.toLowerCase();if(host!='youtu.be'&&host!='youtube.com'&&!host.endsWith('.youtube.com'))return null;
  final id=host=='youtu.be'?(uri.pathSegments.isEmpty?'':uri.pathSegments.first):uri.queryParameters['v'];
  return RegExp(r'^[A-Za-z0-9_-]{11}$').hasMatch(id ?? '')?id:null;
}
Future<Map<String,dynamic>> _autoJson(String path,{http.Client? client}) async {
  final transport=client ?? http.Client();
  try {final r=await transport.get(Uri.parse('$_may$path'),headers:_mayHeaders).timeout(const Duration(seconds:15));if(r.statusCode!=200||r.body.length>6000000)throw StateError('Danh mục HTTP ${r.statusCode}');return Map<String,dynamic>.from(jsonDecode(r.body) as Map);}
  finally{if(client==null)transport.close();}
}
List<MediaItem> _remember(List<MediaItem> rows) {final playable=rows.where((r)=>r.playable==true).toList();for(final row in rows){_autoLibrary[row.id]=row;if(row.playable==true){_autoSiblings[row.id]=playable;}}return rows;}
Future<List<MediaItem>> quangAutoBrowse(String parent,{http.Client? client,String query=''}) async {
  if(parent==AudioService.browsableRootId) { return [
    for(final entry in const {'aa:tv':'Truyền hình','aa:radio':'Radio','aa:podcast':'Podcast','aa:tube':'QuangTube'}.entries)
      MediaItem(id:entry.key,title:entry.value,playable:false),
  ]; }
  if(parent=='aa:tv')return _remember(await quangAutoMediaItems(client:client));
  if(parent=='aa:radio'||parent=='aa:podcast') {
    final data=await _autoJson('/api/iptv/audio',client:client);final rows=<MediaItem>[];
    for(final raw in (data[parent=='aa:radio'?'radios':'podcasts'] as List? ?? [])) {
      if(raw is! Map)continue;final title=raw['name']?.toString() ?? '';if(title.isEmpty)continue;
      if(parent=='aa:podcast') {final id=raw['id'].toString();if(RegExp(r'^\d+$').hasMatch(id))rows.add(MediaItem(id:'aa:podcast:$id',title:title,playable:false,album:'Podcast'));}
      else {
        final sources=<String>[if(raw['sources'] is List)for(final source in raw['sources'])if(source is Map&&source['url'] is String)source['url'],if(raw['url'] is String)raw['url']];
        final safe=sources.where((u){final p=Uri.tryParse(u);return p!=null&&['http','https'].contains(p.scheme)&&p.host.isNotEmpty&&p.userInfo.isEmpty;}).toList();
        if(safe.isNotEmpty)rows.add(MediaItem(id:'aa:radio:${raw['id']}',title:title,album:'Radio',playable:true,extras:{'sources':safe}));
      }
    }return _remember(rows);
  }
  if(parent.startsWith('aa:podcast:')) {
    final show=parent.substring('aa:podcast:'.length);if(!RegExp(r'^\d+$').hasMatch(show))return [];
    if(!_autoLibrary.containsKey(parent))await quangAutoBrowse('aa:podcast',client:client);
    if(!_autoLibrary.containsKey(parent))return [];
    final data=await _autoJson('/api/iptv/podcasts?id=$show',client:client);final rows=<MediaItem>[];
    for(final raw in data['episodes'] as List? ?? []) {
      if(raw is! Map)continue;final url=raw['url']?.toString() ?? '';final uri=Uri.tryParse(url);
      if(uri==null||!['http','https'].contains(uri.scheme)||uri.host.isEmpty||uri.userInfo.isNotEmpty)continue;
      rows.add(MediaItem(id:'aa:episode:$show:${base64Url.encode(utf8.encode(url))}',title:raw['name']?.toString() ?? 'Tập podcast',album:_autoLibrary[parent]?.title ?? 'Podcast',playable:true,extras:{'sources':[url]}));
    }return _remember(rows);
  }
  if(parent=='aa:tube'||parent=='aa:history') {
    final rows=<MediaItem>[];final rawRows=<dynamic>[];
    if(parent=='aa:history')try {rawRows.addAll(await _autoBridge.invokeListMethod<dynamic>('history') ?? []);}catch(_){}
    if(parent!='aa:history')try {rawRows.addAll(await _autoBridge.invokeListMethod<dynamic>('tubeCatalog',{'query':query}).timeout(const Duration(seconds:20)) ?? []);}catch(_){}
    final ids=<String>{};for(final raw in rawRows){if(raw is! Map)continue;final id=quangAutoTubeId(raw['url']?.toString() ?? '');if(id!=null&&ids.add(id))rows.add(MediaItem(id:'tube:$id',title:raw['title']?.toString() ?? 'YouTube',album:'QuangTube',artist:raw['author']?.toString(),artUri:Uri.https('i.ytimg.com','/vi/$id/hqdefault.jpg'),duration:raw['duration'] is num&&(raw['duration'] as num)>0?Duration(seconds:(raw['duration'] as num).toInt()):null,playable:true,extras:{'author':raw['author']?.toString() ?? 'QuangTube','durationMs':raw['duration'] is num?(raw['duration'] as num).toInt()*1000:0,'resumeMs':raw['positionMs'] is num?(raw['positionMs'] as num).toInt():0}));}
    return _remember([if(parent=='aa:tube'&&query.isEmpty)const MediaItem(id:'aa:history',title:'Đã nghe · Tiếp tục',playable:false),...rows]);
  }
  return [];
}
Future<MediaItem?> quangAutoLibraryItem(String id,{http.Client? client}) async {
  if(_autoLibrary.containsKey(id))return _autoLibrary[id];
  if(id.startsWith('tube:')) {try {final rows=await _autoBridge.invokeListMethod<dynamic>('history') ?? [];for(final raw in rows){if(raw is Map&&'tube:${quangAutoTubeId(raw['url']?.toString() ?? '')}'==id)return _remember([MediaItem(id:id,title:raw['title']?.toString() ?? 'YouTube',album:'QuangTube',artist:raw['author']?.toString(),artUri:Uri.https('i.ytimg.com','/vi/$id/hqdefault.jpg'),duration:raw['duration'] is num&&(raw['duration'] as num)>0?Duration(seconds:(raw['duration'] as num).toInt()):null,playable:true,extras:{'author':raw['author']?.toString() ?? 'QuangTube','durationMs':raw['duration'] is num?(raw['duration'] as num).toInt()*1000:0,'resumeMs':raw['positionMs'] is num?(raw['positionMs'] as num).toInt():0})]).single;}}catch(_){}return null;}
  if(id.startsWith('aa:radio:')){await quangAutoBrowse('aa:radio',client:client);return _autoLibrary[id];}
  if(id.startsWith('aa:episode:')){final parts=id.split(':');if(parts.length==4)await quangAutoBrowse('aa:podcast:${parts[2]}',client:client);return _autoLibrary[id];}
  return quangAutoMediaItem(id,client:client);
}
List<MediaItem> quangAutoQueue(MediaItem item)=>_autoSiblings[item.id] ?? [item];
Future<List<String>> quangAutoLibrarySources(MediaItem item,{bool fresh=false}) async {
  if(item.id.startsWith('tube:')) {final data=await _autoBridge.invokeMapMethod<String,dynamic>('tubeSource',{'id':item.id.substring(5),'fresh':fresh}).timeout(const Duration(seconds:25));final url=data?['url']?.toString() ?? '';final uri=Uri.tryParse(url);if(uri==null||uri.scheme!='https'||uri.host.isEmpty)throw StateError('Không có nguồn âm thanh YouTube');return [url];}
  if(item.extras?['sources'] is List)return (item.extras!['sources'] as List).whereType<String>().toList();
  return quangAutoPlaybackSources(item);
}

Future<List<MediaItem>> quangAutoSearch(String query,{http.Client? client,String? source}) async {
 var text=query.trim().replaceFirst(RegExp(r'^(?:tìm(?: kiếm)?|phát|mở|nghe|play)\s+(?:(?:bài(?: hát)?|nhạc|kênh|video)\s+)?',caseSensitive:false),'');
 final digits={'một':'1','hai':'2','ba':'3','bốn':'4','năm':'5','sáu':'6','bảy':'7','tám':'8','chín':'9'};
 text=text.replaceFirstMapped(RegExp(r'^v\s*t\s*v\s*(một|hai|ba|bốn|năm|sáu|bảy|tám|chín)\b',caseSensitive:false),(m)=>'VTV${digits[m[1]!.toLowerCase()]}');
 if(text.isEmpty)return quangAutoBrowse('aa:history',client:client);
 if(source=='aa:tube')return quangAutoBrowse('aa:tube',query:text,client:client);
 String normal(String value){var n=value.toLowerCase();for(final group in const {'[àáảãạăằắẳẵặâầấẩẫậ]':'a','[èéẻẽẹêềếểễệ]':'e','[ìíỉĩị]':'i','[òóỏõọôồốổỗộơờớởỡợ]':'o','[ùúủũụưừứửữự]':'u','[ỳýỷỹỵ]':'y','đ':'d'}.entries){n=n.replaceAll(RegExp(group.key),group.value);}return n.replaceAll(RegExp(r'[^a-z0-9]'),'');}
 final wanted=normal(text);final local=<MediaItem>[];
 if(source=='aa:podcast'){
  final shows=await quangAutoBrowse('aa:podcast',client:client);final matched=shows.where((item)=>normal(item.title).contains(wanted)).toList();
  final candidates=(matched.isNotEmpty?matched:shows).take(3);
  final episodes=await Future.wait(candidates.map((show)=>quangAutoBrowse(show.id,client:client)));
  return episodes.expand((rows)=>rows).where((item)=>item.playable==true&&(matched.isNotEmpty||normal(item.title).contains(wanted))).take(40).toList();
 }
 final groups=source=='aa:tv'?['aa:tv']:source=='aa:radio'?['aa:radio']:['aa:tv','aa:radio'];
 for(final group in groups){try{local.addAll((await quangAutoBrowse(group,client:client)).where((item)=>normal(item.title).contains(wanted)));}catch(_) {}}
 if(local.isNotEmpty||source=='aa:tv'||source=='aa:radio')return local;
 return quangAutoBrowse('aa:tube',query:text,client:client);
}
