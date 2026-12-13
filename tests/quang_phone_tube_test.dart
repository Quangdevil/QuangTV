import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:tv_viewer/screens/quang_native_tube.dart';

void main(){
 TestWidgetsFlutterBinding.ensureInitialized();
 const channel=MethodChannel('quangtv/modules');
 testWidgets('phone suggestions debounce, fill a word and select to search',(tester)async{
  SharedPreferences.setMockInitialValues({});final suggestions=<String>[],catalogs=<String>[];
  TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(channel,(call)async{
   if(call.method=='history')return {'searches':[],'videos':[]};
   if(call.method=='catalog'){catalogs.add(call.arguments['query'] as String);return [];}
   if(call.method=='suggest'){suggestions.add(call.arguments['query'] as String);return ['nhạc trẻ','nhạc trẻ remix'];}
   return null;
  });
  await tester.pumpWidget(MaterialApp(home:Scaffold(body:QuangNativeTube(fullscreen:false,onFullscreen:(_){}))));await tester.pumpAndSettle();
  await tester.enterText(find.byKey(const ValueKey('tube-search')),'nhac');await tester.pump(const Duration(milliseconds:180));expect(suggestions,isEmpty);
  await tester.pump(const Duration(milliseconds:150));await tester.pumpAndSettle();expect(suggestions,['nhac']);expect(find.byKey(const ValueKey('tube-suggestions')),findsOneWidget);
  await tester.tap(find.byTooltip('Điền từ khóa').first);await tester.pump(const Duration(milliseconds:350));await tester.pumpAndSettle();expect(catalogs,['']);expect((tester.widget(find.byKey(const ValueKey('tube-search'))) as TextField).controller!.text,'nhạc trẻ');
  await tester.tap(find.text('nhạc trẻ remix'));await tester.pumpAndSettle();expect(catalogs.last,'nhạc trẻ remix');expect(find.byKey(const ValueKey('tube-suggestions')),findsNothing);
  await tester.pumpWidget(const SizedBox());
 });
 testWidgets('late phone suggestions cannot replace a newer query; URLs are private',(tester)async{
  SharedPreferences.setMockInitialValues({});final old=Completer<dynamic>();final calls=<String>[];
  TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(channel,(call)async{
   if(call.method=='history')return {'searches':[],'videos':[]};if(call.method=='catalog')return [];
   if(call.method=='suggest'){final q=call.arguments['query'] as String;calls.add(q);if(q=='nhac')return old.future;return ['gợi ý mới'];}return null;
  });
  await tester.pumpWidget(MaterialApp(home:Scaffold(body:QuangNativeTube(fullscreen:false,onFullscreen:(_){}))));await tester.pumpAndSettle();
  final field=find.byKey(const ValueKey('tube-search'));await tester.enterText(field,'nhac');await tester.pump(const Duration(milliseconds:300));await tester.pump();
  await tester.enterText(field,'nhac tre');await tester.pump(const Duration(milliseconds:300));await tester.pumpAndSettle();expect(find.text('gợi ý mới'),findsOneWidget);
  old.complete(['gợi ý cũ']);await tester.pumpAndSettle();expect(find.text('gợi ý cũ'),findsNothing);expect(find.text('gợi ý mới'),findsOneWidget);
  final count=calls.length;await tester.enterText(field,'https://example.org/private');await tester.pump(const Duration(milliseconds:400));await tester.pumpAndSettle();expect(calls.length,count);expect(find.byKey(const ValueKey('tube-suggestions')),findsNothing);await tester.pumpWidget(const SizedBox());
 });
}
