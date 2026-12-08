import 'dart:async';
import 'package:flutter/foundation.dart';
import 'package:audio_service/audio_service.dart';
import 'package:just_audio/just_audio.dart';
import 'package:video_player/video_player.dart';
import '../utils/logger_service.dart';

/// Background audio handler that creates a foreground service notification
/// for media playback (like Chrome/Spotify). This keeps audio alive when
/// the app is in the background and shows media controls in the notification.
///
/// Uses just_audio for actual background playback because video_player's
/// ExoPlayer surface is destroyed when the app goes to background on Android 14+.
class BackgroundAudioHandler extends BaseAudioHandler with SeekHandler {
  VideoPlayerController? _videoController;
  int _playbackGeneration = 0;
  StreamSubscription<PlayerState>? _audioStateSubscription;
  final AudioPlayer _audioPlayer = AudioPlayer();
  String _channelCategory = '';
  Object? _owner;
  Listenable? _attached;
  bool Function()? _attachedPlaying;
  Duration Function()? _attachedPosition;
  Future<void> Function(Duration)? _attachedSeek;
  Future<void> Function()? _attachedPlay, _attachedPause;
  bool _controllerBackground = false;
  bool get controllerBackground => _controllerBackground;
  bool ownedBy(Object owner) => identical(_owner, owner);
  Duration get backgroundPosition => _controllerBackground ? (_attachedPosition?.call() ?? Duration.zero) : _audioPlayer.position;
  bool _isBackgroundActive = false;

  static BackgroundAudioHandler? _instance;

  /// Singleton access — initialized via AudioService.init() in main.dart
  static BackgroundAudioHandler? get instance => _instance;

  BackgroundAudioHandler() {
    _instance = this;
    _audioStateSubscription = _audioPlayer.playerStateStream.listen((value) {
      if (!_isBackgroundActive || _controllerBackground) return;
      if (value.processingState == ProcessingState.completed) {
        unawaited(stop());
      } else {
        _updatePlaybackState(
          playing: value.playing,
          state:
              value.processingState == ProcessingState.loading ||
                  value.processingState == ProcessingState.buffering
              ? AudioProcessingState.loading
              : AudioProcessingState.ready,
        );
      }
    });
    // Set initial playback state
    playbackState.add(
      PlaybackState(
        controls: [MediaControl.play, MediaControl.stop],
        processingState: AudioProcessingState.idle,
        playing: false,
      ),
    );
  }

  /// Retain the actual native player. No source reopen, proxy, or second decoder.
  void attachPlayback({required Object owner, required Listenable controller,
    required bool Function() playing, required Duration Function() position,
    required Future<void> Function() play, required Future<void> Function() pause,
    required String name, String? category, Future<void> Function(Duration)? seek}) {
    ++_playbackGeneration;
    unawaited(_audioPlayer.stop());
    _attached?.removeListener(_syncAttached);
    _videoController?.removeListener(_syncVideoState);
    _videoController = null;
    _owner = owner; _attached = controller;
    _attachedPlaying = playing; _attachedPosition = position;
    _attachedPlay = play; _attachedPause = pause; _attachedSeek = seek;
    controller.addListener(_syncAttached);
    updateMetadata(channelName: name, category: category);
  }
  void activateAttachedBackground() {
    if (_attached == null || _attachedPlaying?.call() != true) return;
    _controllerBackground = true; _isBackgroundActive = true;
    _syncAttached();
  }
  void _syncAttached() {
    if (!_controllerBackground || !_isBackgroundActive) return;
    _updatePlaybackState(playing: _attachedPlaying?.call() == true);
  }
  void _clearAttached() {
    _attached?.removeListener(_syncAttached);
    _attached = null; _attachedPlaying = null; _attachedPosition = null;
    _attachedPlay = null; _attachedPause = null; _attachedSeek = null; _controllerBackground = false;
  }

  /// Attach a VideoPlayerController to this handler for background control.
  void attachController(
    VideoPlayerController controller, {
    required String channelName,
    String? category,
    String? streamUrl,
    Object? owner,
  }) {
    _clearAttached();
    _videoController?.removeListener(_syncVideoState);
    _videoController = controller;
    _owner = owner ?? controller;
    controller.addListener(_syncVideoState);
    _channelCategory = category ?? 'Live TV';

    // Update media item metadata (shown in notification)
    mediaItem.add(
      MediaItem(
        id: channelName,
        title: channelName,
        artist: _channelCategory,
        album: 'TV Viewer',
        displayTitle: channelName,
        displaySubtitle: _channelCategory,
        playable: true,
      ),
    );

    _syncVideoState();
    logger.info(
      'Background audio attached: $channelName (url: ${streamUrl != null ? "provided" : "none"})',
    );
  }

  /// Activate background-only audio playback via just_audio.
  /// Call when app goes to background with background playback enabled.
  void attachSource({required Object owner, required String name, required String url, String? category}) {
    _videoController?.removeListener(_syncVideoState);
    _videoController = null;
    _clearAttached();
    _owner = owner;
    updateMetadata(channelName: name, category: category);
  }

  Future<void> activateBackgroundAudio(String url, {Map<String,String>? headers, Duration position = Duration.zero, double volume = 1}) async {
    if (_isBackgroundActive) return;
    final generation = ++_playbackGeneration;
    _isBackgroundActive = true;
    try {
      await _videoController?.pause();
      if (generation != _playbackGeneration) return;
      _updatePlaybackState(playing: false, state: AudioProcessingState.loading);
      await _audioPlayer.setVolume(volume.clamp(0.0, 1.0));
      await _audioPlayer.setUrl(url, headers: headers, initialPosition: position).timeout(const Duration(seconds: 20));
      if (generation != _playbackGeneration) return;
      unawaited(
        _audioPlayer.play().catchError((Object error) async {
          if (generation != _playbackGeneration) return;
          await stop();
          logger.error('Background audio failed', error);
        }),
      );
      _updatePlaybackState(playing: _audioPlayer.playing);
    } catch (error) {
      if (generation != _playbackGeneration) return;
      await stop();
      logger.error('Failed to activate background audio', error);
    }
  }

  /// Deactivate background audio and resume video player.
  /// Call when app returns to foreground.
  Future<void> deactivateBackgroundAudio({bool resumeVideo = true}) async {
    ++_playbackGeneration;
    if (_controllerBackground) {
      _controllerBackground = false; _isBackgroundActive = false;
      return; // The same controller is already rendering the foreground again.
    }
    if (!_isBackgroundActive) return;
    final wasPlaying = _audioPlayer.playing;
    final position = _audioPlayer.position;
    _isBackgroundActive = false;

    try {
      await _audioPlayer.stop();
      // Resume video player now that surface is available again
      if (resumeVideo && wasPlaying) {
        await _videoController?.seekTo(position);
        await _videoController?.play();
      }
      logger.info('Background audio deactivated, video resumed');
    } catch (e) {
      logger.error('Failed to deactivate background audio: $e');
    }
  }

  /// Whether background audio-only mode is currently active
  bool get isBackgroundActive => _isBackgroundActive;

  /// Detach the controller (when player screen is disposed).
  void detachController({Object? owner}) {
    if (owner != null && !ownedBy(owner)) return;
    _owner = null;
    _clearAttached();
    ++_playbackGeneration;
    _videoController?.removeListener(_syncVideoState);
    _videoController = null;
    if (_isBackgroundActive) {
      _audioPlayer.stop();
      _isBackgroundActive = false;
    }
    _updatePlaybackState(playing: false, state: AudioProcessingState.idle);
    mediaItem.add(null);
    queue.add([]);
    logger.info('Background audio detached');
  }

  /// Update the channel name in the notification (e.g., when switching channels).
  void updateMetadata({required String channelName, String? category}) {
    _channelCategory = category ?? 'Live TV';
    mediaItem.add(
      MediaItem(
        id: channelName,
        title: channelName,
        artist: _channelCategory,
        album: 'TV Viewer',
        displayTitle: channelName,
        displaySubtitle: _channelCategory,
        playable: true,
      ),
    );
  }

  void _syncVideoState() {
    if (_isBackgroundActive) return;
    final value = _videoController?.value;
    _updatePlaybackState(
      playing: value?.isInitialized == true && value!.isPlaying,
      state: value?.isInitialized == true
          ? AudioProcessingState.ready
          : AudioProcessingState.idle,
    );
  }

  @override
  Future<void> seek(Duration position) async {
    if(_controllerBackground){await _attachedSeek?.call(position);}
    else if(_isBackgroundActive){await _audioPlayer.seek(position);}
    else {await _videoController?.seekTo(position);}
    _updatePlaybackState(playing:_controllerBackground?_attachedPlaying?.call()==true:_isBackgroundActive?_audioPlayer.playing:_videoController?.value.isPlaying==true);
  }
  @override
  Future<void> play() async {
    if (_controllerBackground) { await _attachedPlay?.call(); _syncAttached(); return; }
    if (_isBackgroundActive && _audioPlayer.audioSource != null) {
      unawaited(_audioPlayer.play());
      _updatePlaybackState(playing: _audioPlayer.playing);
    } else if (_videoController?.value.isInitialized == true) {
      await _videoController!.play();
      _syncVideoState();
    } else {
      _updatePlaybackState(playing: false, state: AudioProcessingState.idle);
    }
  }

  @override
  Future<void> pause() async {
    ++_playbackGeneration;
    if (_controllerBackground) { await _attachedPause?.call(); _syncAttached(); return; }
    if (_isBackgroundActive) {
      await _audioPlayer.pause();
      _updatePlaybackState(playing: false);
    } else {
      await _videoController?.pause();
      _syncVideoState();
    }
  }

  @override
  Future<void> stop() => _stopPlayback();

  Future<void> _stopPlayback({bool invalidate = true}) async {
    if (invalidate) ++_playbackGeneration;
    _isBackgroundActive = false;
    _controllerBackground = false;
    await _attachedPause?.call();
    await _audioPlayer.stop();
    await _videoController?.pause();
    _updatePlaybackState(playing: false, state: AudioProcessingState.idle);
    mediaItem.add(null);
    queue.add([]);
    await super.stop();
  }

  void _updatePlaybackState({
    required bool playing,
    AudioProcessingState state = AudioProcessingState.ready,
  }) {
    playbackState.add(
      PlaybackState(
        updatePosition: _controllerBackground ? (_attachedPosition?.call() ?? Duration.zero) : _isBackgroundActive ? _audioPlayer.position : (_videoController?.value.position ?? Duration.zero),
        controls: state == AudioProcessingState.idle
            ? const []
            : [
                if (queue.value.length>1) MediaControl.skipToPrevious,
                if (playing) MediaControl.pause else MediaControl.play,
                if (queue.value.length>1) MediaControl.skipToNext,
                MediaControl.stop,
              ],
        systemActions: state == AudioProcessingState.idle
            ? const {}
            : {MediaAction.play, MediaAction.pause, MediaAction.stop, MediaAction.seek, MediaAction.playFromSearch, if(queue.value.length>1)...{MediaAction.skipToNext,MediaAction.skipToPrevious}},
        processingState: state,
        playing: playing,
      ),
    );
  }

  /// Dispose the just_audio player (call on app termination)
  Future<void> disposeAudioPlayer() async {
    ++_playbackGeneration;
    _videoController?.removeListener(_syncVideoState);
    _clearAttached();
    await _audioStateSubscription?.cancel();
    await _audioPlayer.dispose();
  }
}

/// Initialize the audio service (call once in main.dart).
/// Returns the handler instance for use throughout the app.
Future<BackgroundAudioHandler> initAudioService() async {
  final handler = await AudioService.init(
    builder: () => BackgroundAudioHandler(),
    config: const AudioServiceConfig(
      androidNotificationChannelId: 'com.tvviewer.app.audio',
      androidNotificationChannelName: 'TV Viewer Playback',
      androidNotificationChannelDescription: 'Shows when TV/Radio is playing',
      androidNotificationOngoing: false,
      androidStopForegroundOnPause: true,
      androidResumeOnClick: false,
      androidNotificationIcon: 'drawable/ic_notification',
    ),
  );
  logger.info('Audio service initialized');
  return handler;
}
