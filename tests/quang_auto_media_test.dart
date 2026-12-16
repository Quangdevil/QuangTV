import 'dart:convert';
import 'package:flutter/services.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:audio_service/audio_service.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:tv_viewer/services/quang_auto_media.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  test('Voice TV query remains TV rather than searching Tube', () async {
    SharedPreferences.setMockInitialValues({'quangtv_auto_channels':jsonEncode([{'name':'VTV1 HD','url':'https://example.org/vtv1'}])});
    final client=MockClient((request)async=>http.Response(jsonEncode({'radios':[],'podcasts':[]}),200));
    final rows=await quangAutoSearch('phát kênh VTV1',client:client);
    expect(rows.single.id,'https://example.org/vtv1');
  });
  test('Auto root has four browsable libraries rather than a flat TV-only list', () async {
    final rows=await quangAutoBrowse(AudioService.browsableRootId);
    expect(rows.map((r)=>r.title),['Truyền hình','Radio','Podcast','QuangTube']);
    expect(rows.every((r)=>r.playable==false),true);
  });
  test('Radio and podcast episodes are authorized from their public catalogs', () async {
    final client=MockClient((request)async{
      expect(request.headers['Origin'],'https://may-viet-web-proxy.daquang.workers.dev');
      if(request.url.path.endsWith('/audio'))return http.Response(jsonEncode({'radios':[{'id':'qa-radio','name':'QA radio','url':'https://example.org/radio'}],'podcasts':[{'id':987654321,'name':'QA podcast'}]}),200);
      return http.Response(jsonEncode({'episodes':[{'name':'Tập 1','url':'https://example.org/ep.mp3'}]}),200,headers:{'content-type':'application/json; charset=utf-8'});
    });
    final radio=await quangAutoBrowse('aa:radio',client:client);expect(radio.single.title,'QA radio');
    expect(await quangAutoLibrarySources(radio.single),['https://example.org/radio']);
    final shows=await quangAutoBrowse('aa:podcast',client:client);expect(shows.single.playable,false);
    final episodes=await quangAutoBrowse(shows.single.id,client:client);expect(episodes.single.title,'Tập 1');
    expect(await quangAutoLibrarySources(episodes.single),['https://example.org/ep.mp3']);
    expect(await quangAutoLibraryItem('aa:radio:unregistered',client:client),isNull);
  });
  test('Tube browses history and recommendations and resolves only valid IDs', () async {
    final calls=<String>[];
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(const MethodChannel('quangtv/auto_audio'),(call)async{
      calls.add(call.method);
      if(call.method=='tubeSource'){expect(call.arguments['id'],'aqz-KE-bpKQ');return {'url':'https://example.org/video.mp4'};}
      return [{'url':'https://www.youtube.com/watch?v=aqz-KE-bpKQ','title':'QA video','positionMs':42000,'author':'QA Artist','duration':245},{'url':'https://youtube.com.evil/watch?v=aqz-KE-bpKQ','title':'invalid'}];
    });
    final rows=await quangAutoBrowse('aa:tube');expect(rows.map((r)=>r.id),['aa:history','tube:aqz-KE-bpKQ']);
    expect(calls, isNot(contains('history')), reason:'Recommendations must not prepend listening history');
    expect(rows.last.artUri.toString(),'https://i.ytimg.com/vi/aqz-KE-bpKQ/hqdefault.jpg');
    expect(rows.last.artist,'QA Artist');expect(rows.last.duration,const Duration(seconds:245));expect(rows.last.extras?['durationMs'],245000);
    expect(await quangAutoLibrarySources(rows.last),['https://example.org/video.mp4']);
    expect(quangAutoTubeId('https://youtube.com.evil/watch?v=aqz-KE-bpKQ'),isNull);
    expect(await quangAutoLibraryItem('tube:not-authorized'),isNull);
    expect(calls,contains('tubeSource'));
    final history=await quangAutoBrowse('aa:history');expect(history.single.extras?['resumeMs'],42000);
    expect(history.single.id,'tube:aqz-KE-bpKQ');
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(const MethodChannel('quangtv/auto_audio'),null);
  });
  test('Media browser reads shared public catalog and ignores malformed entries', () async {
    SharedPreferences.setMockInitialValues({'quangtv_auto_channels': '[{"name":"VTV1","url":"https://example.com/live.m3u8"},{"name":"Duplicate","url":"https://example.com/live.m3u8"},{"name":"Local","url":"file:///secret"},{"url":9}]'});
    final items = await quangAutoMediaItems();
    expect(items, hasLength(1));
    expect(items.single.id, 'https://example.com/live.m3u8');
    expect(items.single.playable, true);
  });
  test('VTV is first in numeric order even when cached catalog is alphabetical', () async {
    SharedPreferences.setMockInitialValues({'quangtv_auto_channels': jsonEncode([
      {'name':'An Giang TV', 'url':'https://example.com/ag'},
      {'name':'VTV10 HD', 'url':'https://example.com/v10'},
      {'name':'VTV3 HD', 'url':'https://example.com/v3'},
      {'name':'VTV1 HD', 'url':'https://example.com/v1'},
      {'name':'VTV2 HD', 'url':'https://example.com/v2'},
    ])});
    final items = await quangAutoMediaItems();
    expect(items.map((i) => i.title), ['VTV1 HD','VTV2 HD','VTV3 HD','VTV10 HD','An Giang TV']);
    final item = await quangAutoMediaItem('https://example.com/v3');
    expect(item?.title, 'VTV3 HD');
    expect(await quangAutoMediaItem('https://unknown.example/live'), isNull);
  });
  test('Cold AA start fetches public catalog without a phone Activity and caches it', () async {
    SharedPreferences.setMockInitialValues({});
    var calls = 0;
    final client = MockClient((request) async {
      calls++;
      expect(request.url.toString(), 'https://iptv-org.github.io/iptv/countries/vn.m3u');
      return http.Response('#EXTM3U\n#EXTINF:-1,VTV1\nhttps://example.com/live.m3u8\n#EXTINF:-1,Local\nfile:///private', 200);
    });
    final items = await quangAutoMediaItems(client: client);
    expect(items.map((i) => i.title), ['VTV1']);
    expect(await quangAutoMediaItems(client: client), hasLength(1));
    expect(calls, 1);
  });
  test('Failed bootstrap remains retryable', () async {
    SharedPreferences.setMockInitialValues({});
    expect(await quangAutoMediaItems(client: MockClient((_) async => http.Response('', 503))), isEmpty);
    final prefs = await SharedPreferences.getInstance();
    expect(prefs.containsKey('quangtv_auto_channels'), false);
  });
  test('VTV playback requests fresh sources while ordinary public URLs stay unchanged', () async {
    var calls = 0;
    final client = MockClient((request) async {
      calls++;
      expect(request.method, 'POST');
      expect(jsonDecode(request.body)['channelId'], '1');
      return http.Response('{}', 503);
    });
    final vtv = MediaItem(id: 'https://example.com/old.m3u8', title: 'VTV1 HD');
    expect(await quangAutoPlaybackSources(vtv, client: client), [vtv.id]);
    expect(calls, 1);
    final other = MediaItem(id: 'https://example.com/radio', title: 'Radio');
    expect(await quangAutoPlaybackSources(other, client: client), [other.id]);
    expect(calls, 1);
    expect(quangAutoPlaybackHeaders(vtv)['Referer'], 'https://vtvgo.vn/');
  });
  test('Empty and damaged catalog produce an empty browser list', () async {
    SharedPreferences.setMockInitialValues({'quangtv_auto_channels': '[]'});
    expect(await quangAutoMediaItems(), isEmpty);
    SharedPreferences.setMockInitialValues({'quangtv_auto_channels': 'broken'});
    expect(await quangAutoMediaItems(), isEmpty);
  });
  test('Tube voice scope skips TV/radio and keeps the clean query',()async{
    final queries=<String>[];
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(const MethodChannel('quangtv/auto_audio'),(call)async{if(call.method=='tubeCatalog'){queries.add(call.arguments['query']);return [{'url':'https://www.youtube.com/watch?v=aqz-KE-bpKQ','title':'VTV1 clip'}];}return [];});
    final client=MockClient((r)async=>throw StateError('Wrong public catalog'));
    final rows=await quangAutoSearch('tìm bài VTV1',source:'aa:tube',client:client);expect(rows.single.id,'tube:aqz-KE-bpKQ');expect(queries,['VTV1']);
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(const MethodChannel('quangtv/auto_audio'),null);
  });
  test('Vietnamese spoken TV number and unaccented radio stay in their scopes',()async{
    SharedPreferences.setMockInitialValues({'quangtv_auto_channels':jsonEncode([{'name':'VTV1 HD','url':'https://example.org/voice-vtv1'}])});
    final tv=await quangAutoSearch('mở kênh VTV một',source:'aa:tv');expect(tv.single.id,'https://example.org/voice-vtv1');
    final client=MockClient((r)async=>http.Response(jsonEncode({'radios':[{'id':'voice-radio','name':'VOV Giao thông Hà Nội','url':'https://example.org/voice-radio'}]}),200,headers:{'content-type':'application/json; charset=utf-8'}));
    final radio=await quangAutoSearch('giao thong ha noi',source:'aa:radio',client:client);expect(radio.single.id,'aa:radio:voice-radio');
    expect(await quangAutoSearch('Không có kênh này',source:'aa:tv'),isEmpty);
  });
  test('Podcast voice returns playable episodes rather than falling into Tube',()async{
    final client=MockClient((r)async=>http.Response(jsonEncode(r.url.path.endsWith('/audio')?{'podcasts':[{'id':887766,'name':'VOV Kinh tế'}]}:{'episodes':[{'name':'Bản tin mới','url':'https://example.org/voice-episode.mp3'}]}),200,headers:{'content-type':'application/json; charset=utf-8'}));
    final rows=await quangAutoSearch('kinh te',source:'aa:podcast',client:client);expect(rows.single.id,startsWith('aa:episode:887766:'));expect(rows.single.playable,true);
  });

}
