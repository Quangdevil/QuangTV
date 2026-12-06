import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:audio_service/audio_service.dart';
import 'package:tv_viewer/services/background_audio_service.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  setUp(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(
          const MethodChannel('com.ryanheise.audio_session'),
          (_) async => null,
        );
  });
  test('closing an old player cannot detach the current background owner', () async {
    final handler = BackgroundAudioHandler();
    final oldOwner = Object(), currentOwner = Object();
    handler.attachSource(owner: currentOwner, name: 'Tube', url: 'https://example.org/video.mp4');
    handler.detachController(owner: oldOwner);
    expect(handler.ownedBy(currentOwner), true);
    expect(handler.mediaItem.value?.title, 'Tube');
    handler.detachController(owner: currentOwner);
    expect(handler.ownedBy(currentOwner), false);
    expect(handler.mediaItem.value, isNull);
    expect(handler.playbackState.value.processingState, AudioProcessingState.idle);
    await handler.disposeAudioPlayer();
  });
  test(
    'Android Auto connection/play/pause without a source cannot claim playback',
    () async {
      final handler = BackgroundAudioHandler();
      expect(
        handler.playbackState.value.processingState,
        AudioProcessingState.idle,
      );
      expect(handler.playbackState.value.playing, false);
      await handler.play();
      expect(handler.playbackState.value.playing, false);
      expect(
        handler.playbackState.value.processingState,
        AudioProcessingState.idle,
      );
      await handler.pause();
      expect(
        handler.playbackState.value.processingState,
        AudioProcessingState.idle,
      );
      await handler.stop();
      expect(handler.mediaItem.value, isNull);
      expect(handler.queue.value, isEmpty);
      expect(handler.playbackState.value.playing, false);
      expect(
        handler.playbackState.value.processingState,
        AudioProcessingState.idle,
      );
      await handler.disposeAudioPlayer();
    },
  );
}
