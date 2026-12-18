import 'dart:convert';
import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';
import 'quang_audio_screen.dart';
import 'quang_proxy_screen.dart';
import 'quang_web_screen.dart';
import '../models/channel.dart';
import 'quang_native_player.dart';
import 'quang_private_screen.dart';
import 'quang_vtv_source.dart';
import 'quang_auto_channels.dart';
import 'quang_may_shell.dart';
import 'quang_native_browser.dart';
import 'quang_native_tube.dart';
import 'quang_update_screen.dart';
import 'quang_social_downloads.dart';

class QuangDiscoverScreen extends StatefulWidget {
  final bool mayHome;
  const QuangDiscoverScreen({super.key, this.mayHome = false});
  @override
  State<QuangDiscoverScreen> createState() => _QuangDiscoverScreenState();
}

class _QuangDiscoverScreenState extends State<QuangDiscoverScreen> {
  static bool licensesAdded = false;
  static const defaultUrl = 'https://iptv-org.github.io/iptv/countries/vn.m3u';
  final urlController = TextEditingController(text: defaultUrl);
  final searchController = TextEditingController();
  List<Channel> channels = [];
  int section = 0;
  Timer? _shareTimer;
  String _sharedVideoText = '';
  bool _readingShare = false;
  Channel? _inlineChannel;
  Channel? _privateChannel;
  Widget? _audioView;
  GlobalKey<QuangNativePlayerState> _privatePlayerKey=GlobalKey<QuangNativePlayerState>();
  GlobalKey<QuangNativePlayerState> _inlineKey = GlobalKey<QuangNativePlayerState>();
  final ScrollController _homeScroll = ScrollController();
  bool _homeFullscreen = false;
  bool _inlineActive = true;
  bool _showTop = false;
  List<String> youtubeHistory = [];
  final podcastFeed = TextEditingController();
  final radioStream = TextEditingController();
  Set<String> favorites = {};
  List<String> recentChannels = [];
  List<Channel> personalChannels = [];
  Set<String> deletedChannels = {};
  List<Channel> privateChannels = [];
  bool loading = false;
  String error = '';

  @override
  void initState() {
    super.initState();
    if (!licensesAdded) { licensesAdded = true; LicenseRegistry.addLicense(() async* { yield LicenseEntryWithLineBreaks(['NewPipeExtractor'], await rootBundle.loadString('assets/licenses/newpipe.txt')); }); }
    _restore();
    if (widget.mayHome) {
      _shareTimer = Timer.periodic(const Duration(seconds: 1), (_) => _consumeVideoShare());
      WidgetsBinding.instance.addPostFrameCallback((_) => _consumeVideoShare());
    }
  }

  Future<void> _consumeVideoShare() async {
    if (!mounted || _readingShare) return;
    _readingShare = true;
    try {
      final text = await const MethodChannel('quangtv/modules').invokeMethod<String>('consumeShare');
      if (mounted && text != null && text.isNotEmpty) {
        setState(() { _sharedVideoText = text; section = 8; _homeFullscreen = false; });
        SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
      }
    } on PlatformException { /* Retain the current task when no share is available. */ }
    finally { _readingShare = false; }
  }

  Future<void> _showSettings() async {
    await showModalBottomSheet<void>(
      context: context,
      builder: (sheetContext) => SafeArea(child: Column(mainAxisSize: MainAxisSize.min, children: [
        const ListTile(title: Text('Cài đặt', style: TextStyle(fontWeight: FontWeight.bold))),
        if (const bool.fromEnvironment('QUANGTV_AUTO'))
          ListTile(leading: const Icon(Icons.auto_mode), title: const Text('Lên xe · Vietmap'), subtitle: const Text('Mở Vietmap thủ công và cài khôi phục phát'), onTap: () async {
            Navigator.pop(sheetContext);
            try { await const MethodChannel('quangtv/auto').invokeMethod<void>('drive'); }
            on PlatformException { if (mounted) ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Không mở được chế độ Lên xe'))); }
          }),
        if (const bool.fromEnvironment('QUANGTV_AUTO'))
          ListTile(leading: const Icon(Icons.directions_car_outlined), title: const Text('Chẩn đoán Android Auto'), onTap: () async {
            Navigator.pop(sheetContext);
            try { await const MethodChannel('quangtv/auto').invokeMethod<void>('diagnostics'); }
            on PlatformException { if (mounted) ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Không mở được chẩn đoán'))); }
          }),
        ListTile(leading: const Icon(Icons.lock_outline), title: const Text('Đổi PIN Private'), onTap: () {
          Navigator.pop(sheetContext);
          QuangPrivateSecurity.configure(context);
        }),
        ListTile(leading: const Icon(Icons.vpn_lock_outlined), title: const Text('Proxy QuangTV'), subtitle: const Text('HTTP / HTTPS / SOCKS5 · Tài khoản · Kiểm tra IP'), onTap: () {
          Navigator.pop(sheetContext);
          Navigator.push(context, MaterialPageRoute(builder: (_) => const QuangProxyScreen()));
        }),
        ListTile(leading: const Icon(Icons.info_outline), title: const Text('Giấy phép phần mềm'), onTap: () { Navigator.pop(sheetContext); showLicensePage(context: context, applicationName: 'QuangTV'); }),
        ListTile(leading: const Icon(Icons.dns_outlined), title: const Text('DNS hệ thống'), subtitle: const Text('Tự động · Google DNS · Nhập thủ công'), onTap: () {
          Navigator.pop(sheetContext);
          _showDnsSettings();
        }),
      ])),
    );
  }

  Future<void> _showDnsSettings() async {
    const bridge = MethodChannel('quangtv/browser');
    String current = 'Xem trạng thái trong cài đặt Android';
    try { current = await bridge.invokeMethod<String>('dnsStatus') ?? current; } on PlatformException { /* Android may restrict this read. */ }
    if (!mounted) return;
    await showDialog<void>(context: context, builder: (dialogContext) => AlertDialog(
      title: const Text('DNS hệ thống'),
      content: SingleChildScrollView(child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text('Hiện tại: $current'),
        const SizedBox(height: 12),
        const Text('Android yêu cầu bạn xác nhận thay đổi DNS trong cài đặt hệ thống. DNS không đổi IP hoặc vị trí sang Mỹ.'),
        ListTile(contentPadding: EdgeInsets.zero, title: const Text('Google DNS'), subtitle: const Text('8.8.8.8 / 8.8.4.4\nPrivate DNS: dns.google'), onTap: () async {
          await Clipboard.setData(const ClipboardData(text: 'dns.google'));
          if (!dialogContext.mounted) return;
          Navigator.pop(dialogContext);
          await _openDnsSystem('Chọn tên máy chủ nhà cung cấp, dán dns.google rồi nhấn Lưu.');
        }),
        ListTile(contentPadding: EdgeInsets.zero, title: const Text('Nhập DNS thủ công'), subtitle: const Text('Nhập tên máy chủ Private DNS trong Android'), onTap: () async {
          Navigator.pop(dialogContext);
          await _openDnsSystem('Chọn tên máy chủ nhà cung cấp và nhập tên DNS của bạn.');
        }),
        ListTile(contentPadding: EdgeInsets.zero, title: const Text('Tự động / Tắt'), subtitle: const Text('Dùng DNS của mạng đang kết nối'), onTap: () async {
          Navigator.pop(dialogContext);
          await _openDnsSystem('Chọn Tự động hoặc Tắt rồi nhấn Lưu trong Android.');
        }),
        const Text('Nếu muốn nhập hai địa chỉ IP: mở Wi-Fi → mạng hiện tại → cài đặt IP tĩnh → DNS 1 / DNS 2. Cần giữ đúng IP và gateway của mạng.'),
      ])),
      actions: [TextButton(onPressed: () => Navigator.pop(dialogContext), child: const Text('Đóng'))],
    ));
  }

  Future<void> _openDnsSystem(String instruction) async {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(instruction), duration: const Duration(seconds: 10)));
    try { await const MethodChannel('quangtv/browser').invokeMethod<void>('dnsSettings'); }
    on PlatformException {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Không mở được trang DNS. Hãy mở Cài đặt Android → Kết nối → DNS riêng tư.')));
    }
  }

  Future<void> _restore() async {
    final prefs = await SharedPreferences.getInstance();
    deletedChannels = (prefs.getStringList('quangtv_deleted_channels') ?? []).toSet();
    urlController.text = prefs.getString('quangtv_playlist') ?? defaultUrl;
    youtubeHistory = prefs.getStringList('quangtv_youtube_search_history') ?? [];
    favorites = (prefs.getStringList('quangtv_favorites') ?? []).toSet();
    for (final item in prefs.getStringList('quangtv_personal_channels') ?? <String>[]) {
      try { final data = jsonDecode(item) as Map<String, dynamic>; personalChannels.add(Channel(name: data['name'] as String, url: data['url'] as String, country: 'Personal')); } catch (_) {}
    }
    for (final item in prefs.getStringList('quangtv_private_channels') ?? <String>[]) {
      try { final data = jsonDecode(item) as Map<String, dynamic>; privateChannels.add(Channel(name: data['name'] as String, url: data['url'] as String, country: 'Private')); } catch (_) {}
    }
    recentChannels = (prefs.getStringList('quangtv_recent_channels') ?? []).where((url) => !privateChannels.any((c) => c.url == url)).toList();
    favorites.removeWhere((url) => privateChannels.any((c) => c.url == url));
    if (mounted) setState(() {});
    final cached = prefs.getString('quangtv_cached_channels');
    if (cached != null) {
      try {
        final list = jsonDecode(cached) as List<dynamic>;
        channels = list.map((v) => Channel(name: v['name'] as String, url: v['url'] as String, logo: v['logo'] as String?, country: 'Vietnam')).toList();
        if (mounted) setState(() {});
      } catch (_) {}
    }
    // Cached channels open instantly. Only fetch on first launch or manual refresh.
    if (mounted && cached == null) await _load();
    await syncQuangAutoChannels(prefs);
    if (mounted && cached != null && channels.any((c) => (c.logo ?? '').isEmpty)) { _refreshLogos(); }
  }

  Future<void> _refreshLogos() async {
    try {
      final response = await http.get(Uri.parse(urlController.text.trim())).timeout(const Duration(seconds:20));
      if (response.statusCode != 200 || !mounted) return;
      final byUrl = <String,String>{}; final byName = <String,String>{}; final byVtv = <String,String>{};
      String name = ''; String? logo;
      for (final raw in response.body.split(RegExp(r'\r?\n'))) {
        final line = raw.trim();
        if (line.startsWith('#EXTINF:')) {
          name = line.contains(',') ? line.substring(line.indexOf(',')+1).trim() : '';
          logo = RegExp(r'tvg-logo="([^"]*)"').firstMatch(line)?.group(1);
        } else if (line.isNotEmpty && !line.startsWith('#')) {
          if (Uri.tryParse(logo ?? '')?.scheme == 'https') {
            byUrl[line] = logo!; byName[name] = logo;
            final id = QuangVtvSource.channelId(name); if (id != null) byVtv[id] = logo;
          }
          logo = null;
        }
      }
      if (!mounted) return;
      setState(() => channels = channels.map((c) => c.copyWith(logo: byUrl[c.url] ?? byName[c.name] ?? byVtv[QuangVtvSource.channelId(c.name)] ?? c.logo)).toList());
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString('quangtv_cached_channels',jsonEncode(channels.map((c)=>{'name':c.name,'url':c.url,'logo':c.logo}).toList()));
    } catch (_) { /* Existing channels and playback remain available offline. */ }
  }

  Future<void> _load() async {
    final uri = Uri.tryParse(urlController.text.trim());
    if (uri == null || uri.scheme != 'https') {
      setState(() => error = 'Chỉ hỗ trợ liên kết HTTPS hợp lệ');
      return;
    }
    final savedPrefs = await SharedPreferences.getInstance();
    await savedPrefs.setString('quangtv_playlist', uri.toString());
    setState(() { loading = true; error = ''; });
    try {
      final response = await http.get(uri).timeout(const Duration(seconds: 20));
      if (response.statusCode != 200) throw Exception('HTTP ${response.statusCode}');
      if (response.body.length > 6000000) throw Exception('Danh sách quá lớn');
      final lines = response.body.split(RegExp(r'\r?\n'));
      final result = <Channel>[];
      String name = '';
      String? logo;
      final headers = <String, String>{};
      for (final line in lines) {
        final s = line.trim();
        if (s.startsWith('#EXTINF:')) {
          name = s.contains(',') ? s.substring(s.indexOf(',') + 1).trim() : 'Kênh TV';
          logo = RegExp(r'tvg-logo="([^"]*)"').firstMatch(s)?.group(1);
        } else if (s.startsWith('#EXTVLCOPT:http-user-agent=')) {
          headers['User-Agent'] = s.substring('#EXTVLCOPT:http-user-agent='.length).trim();
        } else if (s.startsWith('#EXTVLCOPT:http-referrer=')) {
          headers['Referer'] = s.substring('#EXTVLCOPT:http-referrer='.length).trim();
        } else if (s.startsWith('#EXTHTTP:')) {
          try {
            final data = jsonDecode(s.substring('#EXTHTTP:'.length)) as Map<String, dynamic>;
            for (final key in ['User-Agent', 'Referer', 'Cookie', 'Authorization']) {
              if (data[key] is String) headers[key] = data[key] as String;
            }
          } catch (_) {}
        } else if (s.isNotEmpty && !s.startsWith('#')) {
          final stream = Uri.tryParse(s);
          if (stream != null && (stream.scheme == 'https' || stream.scheme == 'http')) {
            result.add(Channel(name: name.isEmpty ? 'Kênh TV' : name, url: s, logo: logo, country: 'Vietnam'));
            if (headers.isNotEmpty) await savedPrefs.setString('quangtv_headers_${base64Url.encode(utf8.encode(s))}', jsonEncode(headers));
          }
          name = '';
          headers.clear();
        }
      }
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString('quangtv_playlist', uri.toString());
      result.removeWhere((c) => deletedChannels.contains(c.url));
      await prefs.setString('quangtv_cached_channels', jsonEncode(result.map((c) => {'name': c.name, 'url': c.url, 'logo': c.logo}).toList()));
    await syncQuangAutoChannels(prefs);
      if (mounted) setState(() => channels = result);
    } catch (e) {
      if (mounted) setState(() => error = 'Không tải được danh sách: $e');
    } finally {
      if (mounted) setState(() => loading = false);
    }
  }

  Future<String?> _askText(String title, String label, {bool secret = false}) async {
    final controller = TextEditingController();
    final result = await showDialog<String>(context: context, builder: (ctx) => AlertDialog(
      title: Text(title), content: TextField(controller: controller, obscureText: secret, autofocus: true,
      decoration: InputDecoration(labelText: label)),
      actions: [TextButton(onPressed: () => Navigator.pop(ctx), child: const Text('Hủy')),
      FilledButton(onPressed: () => Navigator.pop(ctx, controller.text.trim()), child: const Text('OK'))]));
    controller.dispose();
    return result;
  }
  Future<void> _addPersonalChannel() async {
    final name = await _askText('Thêm kênh cá nhân', 'Tên kênh');
    if (name == null || name.isEmpty || !mounted) return;
    final url = await _askText('Nguồn phát', 'URL video .m3u8 / .mp4');
    if (url == null || !mounted) return;
    final uri = Uri.tryParse(url);
    if (uri == null || !['http', 'https'].contains(uri.scheme)) {
      ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('URL HTTP/HTTPS không hợp lệ')));
      return;
    }
    setState(() {
      deletedChannels.remove(url);
      personalChannels.removeWhere((c) => c.url == url);
      personalChannels.add(Channel(name: name, url: url, country: 'Personal'));
    });
    final prefs = await SharedPreferences.getInstance();
    await prefs.setStringList('quangtv_deleted_channels', deletedChannels.toList());
    await prefs.setStringList('quangtv_personal_channels',
      personalChannels.map((c) => jsonEncode({'name': c.name, 'url': c.url, 'logo': c.logo})).toList());
    await syncQuangAutoChannels(prefs);
  }

  Future<void> _deleteChannel(Channel channel) async {
    final confirmed = await showDialog<bool>(context: context, builder: (ctx) => AlertDialog(
      title: const Text('Xóa kênh đã lưu?'), content: Text(channel.name),
      actions: [
        TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Hủy')),
        FilledButton(onPressed: () => Navigator.pop(ctx, true), child: const Text('Xóa')),
      ],
    ));
    if (confirmed != true || !mounted) return;
    setState(() {
      deletedChannels.add(channel.url);
      personalChannels.removeWhere((c) => c.url == channel.url);
      channels.removeWhere((c) => c.url == channel.url);
      favorites.remove(channel.url);
      recentChannels.removeWhere((url) => url == channel.url);
    });
    final prefs = await SharedPreferences.getInstance();
    await prefs.setStringList('quangtv_deleted_channels', deletedChannels.toList());
    await prefs.setStringList('quangtv_personal_channels', personalChannels.map((c) => jsonEncode({'name': c.name, 'url': c.url, 'logo': c.logo})).toList());
    await prefs.setString('quangtv_cached_channels', jsonEncode(channels.map((c) => {'name': c.name, 'url': c.url, 'logo': c.logo}).toList()));
    await syncQuangAutoChannels(prefs);
    await prefs.setStringList('quangtv_favorites', favorites.toList());
    await prefs.setStringList('quangtv_recent_channels', recentChannels);
  }

  Future<void> _toggleFavorite(Channel c) async {
    setState(() { if (!favorites.add(c.url)) favorites.remove(c.url); });
    final prefs = await SharedPreferences.getInstance();
    await prefs.setStringList('quangtv_favorites', favorites.toList());
  }

  Future<void> _playChannel(Channel c) async {
    if (widget.mayHome) {
      setState(() {
        if (_inlineChannel?.url != c.url || _inlineChannel?.name != c.name) _inlineKey = GlobalKey<QuangNativePlayerState>();
        _inlineChannel = c;
        section = 0;
      });
    }
    recentChannels = [c.url, ...recentChannels.where((url) => url != c.url)].take(30).toList();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setStringList('quangtv_recent_channels', recentChannels);
    if (!mounted) return;
    setState(() {});
    if (!widget.mayHome) {
      await Navigator.push(context, MaterialPageRoute(builder: (_) => QuangNativePlayer(channel: c)));
    }
  }

  Future<void> _removeRecent(String url) async {
    setState(() => recentChannels.removeWhere((item) => item == url));
    await (await SharedPreferences.getInstance()).setStringList('quangtv_recent_channels', recentChannels);
  }

  Future<void> _clearRecents() async {
    final confirm = await showDialog<bool>(context: context, builder: (ctx) => AlertDialog(
      title: const Text('Xóa toàn bộ lịch sử xem?'),
      actions: [
        TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Hủy')),
        FilledButton(onPressed: () => Navigator.pop(ctx, true), child: const Text('Xóa tất cả')),
      ],
    ));
    if (confirm != true || !mounted) return;
    setState(() => recentChannels.clear());
    await (await SharedPreferences.getInstance()).remove('quangtv_recent_channels');
  }

  Future<void> _discoverPodcasts(String topic) async {
    try {
      final uri = Uri.https('itunes.apple.com', '/search', {
        'term': topic, 'media': 'podcast', 'entity': 'podcast',
        'country': 'vn', 'limit': '35',
      });
      final response = await http.get(uri).timeout(const Duration(seconds: 18));
      if (response.statusCode != 200) throw Exception('HTTP ${response.statusCode}');
      final data = jsonDecode(response.body) as Map<String, dynamic>;
      final results = (data['results'] as List<dynamic>? ?? [])
          .whereType<Map<String, dynamic>>()
          .where((item) => Uri.tryParse(item['feedUrl']?.toString() ?? '')?.scheme == 'https')
          .toList();
      if (!mounted) return;
      await showModalBottomSheet<void>(context: context, isScrollControlled: true, builder: (ctx) => SafeArea(
        child: SizedBox(height: MediaQuery.sizeOf(ctx).height * 0.72, child: Column(children: [
          Padding(padding: const EdgeInsets.all(16), child: Text('Podcast: $topic', style: Theme.of(ctx).textTheme.titleLarge)),
          Expanded(child: results.isEmpty
            ? const Center(child: Text('Chưa tìm được RSS âm thanh hợp lệ'))
            : ListView.builder(itemCount: results.length, itemBuilder: (context, index) {
                final item = results[index];
                final title = item['collectionName']?.toString() ?? 'Podcast';
                final feed = item['feedUrl'].toString();
                return ListTile(leading: const Icon(Icons.podcasts), title: Text(title),
                  subtitle: Text(item['artistName']?.toString() ?? ''),
                  onTap: () {
                    Navigator.pop(ctx);
                    _showAudio(QuangAudioScreen(title:title,feedUrl:feed,embedded:widget.mayHome));
                  });
              })),
        ])),
      ));
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('Không tải được thư viện podcast: $e')));
    }
  }

  Future<void> _openPodcast(int appleId, String title) async {
    try {
      final uri = Uri.https('itunes.apple.com', '/lookup', {'id': '$appleId', 'entity': 'podcast'});
      final response = await http.get(uri).timeout(const Duration(seconds: 15));
      if (response.statusCode != 200) throw Exception('Danh mục HTTP ${response.statusCode}');
      final data = jsonDecode(response.body) as Map<String, dynamic>;
      final results = data['results'] as List<dynamic>? ?? [];
      if (results.isEmpty) throw Exception('Không tìm thấy chương trình');
      final feed = (results.first as Map<String, dynamic>)['feedUrl'] as String?;
      if (feed == null || Uri.tryParse(feed)?.scheme != 'https') throw Exception('Không có RSS HTTPS hợp lệ');
      if (!mounted) return;
      _showAudio(QuangAudioScreen(title:title,feedUrl:feed,embedded:widget.mayHome));
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('Không tải được podcast: $e')));
    }
  }

  void _openRadio(String title, String url) {
    _showAudio(QuangAudioScreen(title:title,streamUrl:url,embedded:widget.mayHome));
  }

  Future<void> _openYoutube([String query = '']) async {
    if (widget.mayHome) { setState(()=>section=1); return; }
    final parsed = Uri.tryParse(query);
    final isYoutubeLink = parsed != null && parsed.scheme == 'https' &&
      (parsed.host == 'youtu.be' || parsed.host == 'youtube.com' || parsed.host.endsWith('.youtube.com'));
    final target = isYoutubeLink ? parsed : query.isEmpty
      ? Uri.parse('https://m.youtube.com/')
      : Uri.https('m.youtube.com', '/results', {'search_query': query});
    FocusScope.of(context).unfocus();
    try {
      await const MethodChannel('quangtv/youtube').invokeMethod<bool>('open', {'url': target.toString(), 'searchHistory': youtubeHistory});
    } on PlatformException catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('Không mở được QuangTube: ${e.message}')));
    }
  }

  @override
  void dispose() {
    _shareTimer?.cancel();
    _homeScroll.dispose();
    urlController.dispose();
    searchController.dispose();
    podcastFeed.dispose();
    radioStream.dispose();
    super.dispose();
  }

  void _moduleFullscreen(bool value) {
    if (!mounted) return;
    setState(()=>_homeFullscreen=value);
    SystemChrome.setEnabledSystemUIMode(value ? SystemUiMode.immersiveSticky : SystemUiMode.edgeToEdge);
  }
  void _showAudio(QuangAudioScreen audio) {
    if (widget.mayHome) { setState(()=>_audioView=audio); }
    else { Navigator.push(context,MaterialPageRoute(builder:(_)=>audio)); }
  }
  Future<void> _mayTask(String task) async {
    setState(() { _inlineActive = false; _homeFullscreen=false; });
    SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
    try {
    switch (task) {
      case 'tv': setState(() => section = 0); break;
      case 'podcast': setState(() { section = 2; _audioView=null; }); break;
      case 'radio': setState(() { section = 3; _audioView=null; }); break;
      case 'favorites': setState(() => section = 4); break;
      case 'youtube': setState(()=>section=1); break;
      case 'private':
        if (await QuangPrivateSecurity.verify(context) && mounted) {
          setState(() { _privateChannel=null; section=5; });
        }
        break;
      case 'iptv': setState(()=>section=0); break;
      case 'browser': setState(()=>section=6); break;
      case 'proxy': await Navigator.push(context, MaterialPageRoute(builder: (_) => const QuangProxyScreen())); break;
      case 'update': await Navigator.push(context, MaterialPageRoute(builder: (_) => const QuangUpdateScreen())); break;
      case 'settings': await _showSettings(); break;
      case 'downloads': setState(()=>section=7); break;
      case 'social': setState(()=>section=8); break;
    }
    } finally {
      if (mounted) setState(() => _inlineActive = true);
    }
  }

  Widget _mayTelevision(List<Channel> shown) => SafeArea(child: LayoutBuilder(builder: (context, constraints) {
    final all = [...personalChannels, ...channels].where((c) => !deletedChannels.contains(c.url) && !privateChannels.any((p) => p.url == c.url)).toList();
    final recent = recentChannels.expand((url) => all.where((c) => c.url == url)).toList();
    if (_inlineChannel == null && all.isNotEmpty) {
      _inlineChannel = all.firstWhere((c) => RegExp(r'^VTV\s*3(?:\D|$)', caseSensitive:false).hasMatch(c.name), orElse: () => all.first);
    }
    final featured = _inlineChannel;
    final player = featured == null ? const Center(child: Text('Đang tải kênh…')) : QuangNativePlayer(
      key: _inlineKey, channel: featured, embedded: true, active: _inlineActive,
      onFullscreenChanged: (value) {
        if (mounted && value != _homeFullscreen) setState(() => _homeFullscreen = value);
      },
    );
    if (_homeFullscreen) return player;
    final header = Container(color: QuangMayShell.background, padding: const EdgeInsets.symmetric(horizontal:16,vertical:6),
      child: Column(children:[
        Row(children:[const Expanded(child:Text('Kênh truyền hình',style:TextStyle(fontSize:16,fontWeight:FontWeight.w600))),
          IconButton(tooltip:'Ưa thích',onPressed:()=>_mayTask('favorites'),icon:const Icon(Icons.star_border)),
          IconButton(tooltip:'Tải lại danh sách',onPressed:loading ? null : _load,icon:const Icon(Icons.refresh)),
        ]),
        SizedBox(height:44,child:TextField(controller:searchController,onChanged:(_)=>setState((){}),decoration:InputDecoration(
          prefixIcon:const Icon(Icons.search),hintText:'Tìm kênh TV',isDense:true,suffixIcon:searchController.text.isEmpty ? null : IconButton(tooltip:'Xóa tìm kiếm',onPressed:(){searchController.clear();setState((){});},icon:const Icon(Icons.close))))),
        if (loading) const LinearProgressIndicator(),
      ]));
    return Column(children:[
      Padding(padding:const EdgeInsets.fromLTRB(12,4,12,0),child:Column(children:[
        Row(children:[if (featured != null) Expanded(child:Text(featured.name,maxLines:1,overflow:TextOverflow.ellipsis,style:const TextStyle(fontSize:15,fontWeight:FontWeight.w600))),
          IconButton(key:const ValueKey('home-fullscreen'),tooltip:'Toàn màn hình',onPressed:featured==null ? null : ()=>_inlineKey.currentState?.toggleFullscreen(),icon:const Icon(Icons.fullscreen)),
        ]),
        ClipRRect(borderRadius:BorderRadius.circular(12),child:SizedBox(height:(constraints.maxHeight*.29).clamp(110.0,220.0),width:double.infinity,child:player)),
      ])),
      Expanded(child:NotificationListener<ScrollNotification>(onNotification:(notification){
        final show = _homeScroll.hasClients && _homeScroll.offset > 260;
        if (show != _showTop) setState(()=>_showTop=show);
        return false;
      },child:CustomScrollView(key:const ValueKey('may-channel-list'),controller:_homeScroll,slivers:[
        SliverToBoxAdapter(child:Padding(padding:const EdgeInsets.symmetric(horizontal:16),child:Column(children:[
          ExpansionTile(tilePadding:EdgeInsets.zero,title:const Text('Nguồn, lịch sử & tác vụ',style:TextStyle(fontSize:12)),children:[
            Wrap(spacing:8,children:[TextButton.icon(onPressed:()=>_mayTask('youtube'),icon:const Icon(Icons.smart_display_outlined),label:const Text('QuangTube')),
              TextButton.icon(onPressed:()=>_mayTask('browser'),icon:const Icon(Icons.public),label:const Text('Trình duyệt'))]),
      ExpansionTile(key: const ValueKey('may-sources'), tilePadding: EdgeInsets.zero, title: const Text('Nguồn & kênh đã lưu', style: TextStyle(fontSize: 13)), children: [
        TextField(controller: urlController, keyboardType: TextInputType.url, decoration: const InputDecoration(labelText: 'Link M3U (có thể nhập tay)')),
        Wrap(spacing: 8, children: [
          TextButton(onPressed: loading ? null : _load, child: const Text('Tải danh sách')),
          TextButton.icon(onPressed: _addPersonalChannel, icon: const Icon(Icons.add), label: const Text('Thêm kênh')),
          TextButton(onPressed: () { urlController.text = defaultUrl; _load(); }, child: const Text('TV Việt Nam · GitHub')),
          TextButton(onPressed: () => Navigator.push(context, MaterialPageRoute(builder: (_) => QuangWebScreen(title: 'VTVgo · Xem lại', initialUrl: Uri.parse('https://vtvgo.vn/')))), child: const Text('VTVgo · Xem lại')),
        ]),
      ]),
      if (recent.isNotEmpty) ExpansionTile(tilePadding: EdgeInsets.zero, title: const Text('Kênh đã xem gần đây', style: TextStyle(fontSize: 13)), children: [
        Align(alignment: Alignment.centerRight, child: TextButton(onPressed: _clearRecents, child: const Text('Xóa tất cả'))),
        for (final c in recent) ListTile(title: Text(c.name), onTap: () => _playChannel(c), trailing: IconButton(tooltip: 'Xóa lịch sử kênh', icon: const Icon(Icons.close), onPressed: () => _removeRecent(c.url))),
      ]),
          ]),
        ]))),
        SliverPersistentHeader(pinned:true,delegate:QuangPinnedHeader(height:112,child:header)),
        SliverToBoxAdapter(child:Padding(padding:const EdgeInsets.fromLTRB(16,5,16,9),child:Text('${shown.length} kênh · VTV ở đầu',style:const TextStyle(fontSize:10,color:Color(0xff93a7b3))))),
        if (error.isNotEmpty) SliverToBoxAdapter(child:Padding(padding:const EdgeInsets.all(16),child:Text(error,style:const TextStyle(color:Colors.orangeAccent)))),
        SliverPadding(padding:const EdgeInsets.symmetric(horizontal:12),sliver:SliverList(delegate:SliverChildBuilderDelegate((context,index){
          final c=shown[index];final selected=featured?.url==c.url;
        return Padding(padding: const EdgeInsets.only(bottom: 8), child: Material(color: selected ? const Color(0xff133934) : const Color(0xff111e29), borderRadius: BorderRadius.circular(13),
          child: ListTile(key: ValueKey('may-channel-$index-${c.url}'), contentPadding: const EdgeInsets.symmetric(horizontal: 12),
            leading: Container(width: 46, height: 38, alignment: Alignment.center, decoration: BoxDecoration(color: const Color(0xffe5efec), borderRadius: BorderRadius.circular(8)),
              child: (c.logo ?? '').isNotEmpty ? Image.network(c.logo!,fit:BoxFit.contain,errorBuilder:(_,error,stack)=>const Icon(Icons.live_tv,color:Color(0xff245f56),size:25)) : const Icon(Icons.live_tv, color: Color(0xff245f56), size: 25)),
            title: Text(c.name, maxLines: 2, overflow: TextOverflow.ellipsis, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600)),
            subtitle: Text(QuangVtvSource.channelId(c.name) != null ? 'VTV' : 'Truyền hình', style: const TextStyle(fontSize: 10, color: Color(0xff93a7b3))),
            trailing: Row(mainAxisSize: MainAxisSize.min, children: [
              IconButton(tooltip: 'Ưa thích', onPressed: () => _toggleFavorite(c), icon: Icon(favorites.contains(c.url) ? Icons.star : Icons.star_border, color: QuangMayShell.mint, size: 21)),
              IconButton(tooltip: 'Xóa kênh', onPressed: () => _deleteChannel(c), icon: const Icon(Icons.more_vert, size: 20)),
            ]), onTap: () => _playChannel(c))));
        },childCount:shown.length))),
        const SliverToBoxAdapter(child:SizedBox(height:12)),
      ]))),
      if (_showTop) Container(key:const ValueKey('home-top-bar'),height:44,color:QuangMayShell.background,alignment:Alignment.centerRight,
        child:TextButton.icon(key:const ValueKey('home-scroll-top'),onPressed:()=>_homeScroll.animateTo(0,duration:const Duration(milliseconds:300),curve:Curves.easeOut),icon:const Icon(Icons.vertical_align_top,size:18),label:const Text('Lên đầu'))),
    ]);
  }));

  Widget _moduleBody(List<Channel> shown,Widget directory) {
    if (section==0) return _mayTelevision(shown);
    if (section==1) return QuangNativeTube(legacySearches:youtubeHistory,fullscreen:_homeFullscreen,onFullscreen:_moduleFullscreen);
    if (section==6) return QuangNativeBrowser(fullscreen:_homeFullscreen,onFullscreen:_moduleFullscreen);
    if (section==7) return const QuangNativeDownloads();
    if (section==8) return QuangSocialDownloads(initialText:_sharedVideoText,fullscreen:_homeFullscreen,onFullscreen:_moduleFullscreen);
    if (section==5) {
      final selected=_privateChannel;
      final player=selected==null ? const SizedBox.shrink() : QuangNativePlayer(key:_privatePlayerKey,channel:selected,startMuted:true,embedded:true,onFullscreenChanged:_moduleFullscreen);
      if (_homeFullscreen && selected!=null) return player;
      return Column(children:[
        ListTile(leading:const Icon(Icons.lock_outline),title:const Text('Private'),trailing:TextButton.icon(onPressed:(){setState((){_privateChannel=null;section=0;});},icon:const Icon(Icons.lock),label:const Text('Khóa'))),
        if(selected!=null) SizedBox(height:(MediaQuery.sizeOf(context).height*.28).clamp(130.0,240.0),width:double.infinity,child:player),
        Expanded(child:QuangPrivateScreen(embedded:true,onPlay:(channel)=>setState((){_privatePlayerKey=GlobalKey<QuangNativePlayerState>();_privateChannel=channel;}))),
      ]);
    }
    if ((section==2 || section==3) && _audioView!=null) return Column(children:[ListTile(leading:IconButton(tooltip:'Danh sách',onPressed:()=>setState(()=>_audioView=null),icon:const Icon(Icons.arrow_back)),title:Text(section==2?'Podcast':'Radio')),Expanded(child:_audioView!)]);
    return directory;
  }

  @override
  Widget build(BuildContext context) {
    final filter = searchController.text.toLowerCase();
    final matching = [...personalChannels, ...channels].where((c) => c.name.toLowerCase().contains(filter) && !deletedChannels.contains(c.url) && !privateChannels.any((p) => p.url == c.url)).toList();
    int priority(Channel channel) {
      if (QuangVtvSource.channelId(channel.name) == null) return 1000;
      final compact = channel.name.toUpperCase().replaceAll(RegExp(r'[^A-Z0-9]'), '');
      return int.parse(RegExp(r'^VTV(\d+)').firstMatch(compact)!.group(1)!);
    }
    final ordered = matching.indexed.toList()..sort((a, b) {
      final difference = priority(a.$2).compareTo(priority(b.$2));
      return difference != 0 ? difference : a.$1.compareTo(b.$1);
    });
    final shown = ordered.map((row) => row.$2).toList();
    final content = SafeArea(child: ListView(padding: const EdgeInsets.all(16), children: [
        if (!widget.mayHome) SizedBox(width: double.infinity, child: SegmentedButton<int>(
          segments: const [ButtonSegment(value: 0, icon: Icon(Icons.live_tv), tooltip: 'TV'), ButtonSegment(value: 1, icon: Icon(Icons.smart_display), tooltip: 'YouTube'), ButtonSegment(value: 2, icon: Icon(Icons.podcasts), tooltip: 'Podcast'), ButtonSegment(value: 3, icon: Icon(Icons.radio), tooltip: 'Radio'), ButtonSegment(value: 4, icon: Icon(Icons.favorite), tooltip: 'Ưa thích')],
          selected: {section},
          onSelectionChanged: (values) { if (values.first == 1) { _openYoutube(); } else { setState(() => section = values.first); } },
        )),
        const SizedBox(height: 12),
        if (section == 0) ...[
        const Text('Truyền hình Việt Nam', style: TextStyle(fontSize: 20, fontWeight: FontWeight.bold)),
        const SizedBox(height: 8),
        TextField(controller: urlController, keyboardType: TextInputType.url,
          decoration: const InputDecoration(labelText: 'Link M3U (có thể nhập tay)', border: OutlineInputBorder())),
        const SizedBox(height: 8),
        Wrap(spacing: 8, children: [
          FilledButton(onPressed: loading ? null : _load, child: const Text('Tải danh sách')),
          OutlinedButton.icon(onPressed: _addPersonalChannel, icon: const Icon(Icons.add), label: const Text('Thêm kênh')),
          OutlinedButton(onPressed: () { urlController.text = defaultUrl; _load(); }, child: const Text('TV Việt Nam · GitHub')),
        ]),
        if (loading) const LinearProgressIndicator(),
        if (error.isNotEmpty) Text(error, style: const TextStyle(color: Colors.red)),
        TextField(controller: searchController, onChanged: (_) => setState(() {}),
          decoration: const InputDecoration(prefixIcon: Icon(Icons.search), hintText: 'Tìm kênh TV')),
        Text('${shown.length} kênh', style: Theme.of(context).textTheme.bodySmall),
        SizedBox(height: 280, child: ListView.builder(itemCount: shown.length, itemBuilder: (context, i) {
          final channel = shown[i];
          return ListTile(dense: true, leading: const Icon(Icons.live_tv), title: Text(channel.name),
            trailing: Row(mainAxisSize: MainAxisSize.min, children: [
              IconButton(tooltip: 'Ưa thích', icon: Icon(favorites.contains(channel.url) ? Icons.favorite : Icons.favorite_border), onPressed: () => _toggleFavorite(channel)),
              IconButton(tooltip: 'Xóa kênh', icon: const Icon(Icons.delete_outline), onPressed: () => _deleteChannel(channel)),
            ]),
            onTap: () => _playChannel(channel));
        })),
        ],
        if (section == 0) ...[
          const Divider(),
          Row(children: [
            const Expanded(child: Text('Kênh đã xem gần đây', style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold))),
            if (recentChannels.isNotEmpty) TextButton.icon(onPressed: _clearRecents, icon: const Icon(Icons.delete_sweep), label: const Text('Xóa tất cả')),
          ]),
          for (final url in recentChannels)
            for (final c in [...personalChannels, ...channels].where((c) => c.url == url && !privateChannels.any((p) => p.url == c.url)))
              Dismissible(
                key: ValueKey('recent_$url'),
                direction: DismissDirection.horizontal,
                background: Container(color: Colors.red.shade700, alignment: Alignment.centerLeft, padding: const EdgeInsets.all(12), child: const Icon(Icons.delete, color: Colors.white)),
                secondaryBackground: Container(color: Colors.red.shade700, alignment: Alignment.centerRight, padding: const EdgeInsets.all(12), child: const Icon(Icons.delete, color: Colors.white)),
                onDismissed: (_) => _removeRecent(url),
                child: ListTile(leading: const Icon(Icons.history), title: Text(c.name), onTap: () => _playChannel(c), trailing: IconButton(tooltip: 'Xóa lịch sử kênh', icon: const Icon(Icons.close), onPressed: () => _removeRecent(url))),
              ),
        ],
        if (section == 0) ...[
          const SizedBox(height: 12),
          const Divider(),
          const Text('VTV · Xem lại phim và chương trình',
              style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold)),
          const Text('Mở kho xem lại chính thức của VTVgo ngay trong QuangTV. Nội dung phụ thuộc VTVgo và quyền phát.'),
          ListTile(leading: const Icon(Icons.movie_filter_outlined), title: const Text('VTVgo · Xem lại (web tạm)'), subtitle: const Text('Chọn chương trình trên VTVgo trong QuangTV'), onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => QuangWebScreen(title: 'VTVgo · Xem lại', initialUrl: Uri.parse('https://vtvgo.vn/'))))),
        ],
        if (section == 4) ...[
          const Text('Kênh yêu thích', style: TextStyle(fontSize: 20, fontWeight: FontWeight.bold)),
          for (final c in [...personalChannels, ...channels].where((c) => favorites.contains(c.url) && !privateChannels.any((p) => p.url == c.url)))
            Dismissible(
              key: ValueKey('favorite_${c.url}'),
              direction: DismissDirection.endToStart,
              background: Container(color: Colors.red.shade700, alignment: Alignment.centerRight, padding: const EdgeInsets.only(right: 20), child: const Icon(Icons.heart_broken, color: Colors.white)),
              onDismissed: (_) => _toggleFavorite(c),
              child: ListTile(leading: const Icon(Icons.favorite), title: Text(c.name), onTap: () => _playChannel(c), trailing: IconButton(tooltip: 'Bỏ yêu thích', icon: const Icon(Icons.favorite), onPressed: () => _toggleFavorite(c))),
            ),

        ],
        if (section == 2) ...[
          const Text('Podcast · Phát trong QuangTV', style: TextStyle(fontSize: 20, fontWeight: FontWeight.bold)),
          const Text('Thư viện podcast tiếng Việt · Chọn để nghe ngay'),
          ListTile(leading: const Icon(Icons.child_care), title: const Text('Chú Mèo Đi Dép · Kho truyện cổ tích'), subtitle: const Text('Truyện gia đình, cổ tích cho trẻ'), onTap: () => _openPodcast(1532630528, 'Chú Mèo Đi Dép')),
          ListTile(leading: const Icon(Icons.account_balance_wallet), title: const Text('VOV · Kinh tế Tài chính'), subtitle: const Text('Kinh tế, tài chính và kinh doanh'), onTap: () => _openPodcast(1447843388, 'VOV Kinh tế Tài chính')),
          ListTile(leading: const Icon(Icons.business_center), title: const Text('Business Insights · Vietsuccess'), subtitle: const Text('Quản trị, lãnh đạo, phát triển con người'), onTap: () => _openPodcast(1569229068, 'Business Insights')),
          const Divider(),
          const Text('Khám phá thêm podcast tiếng Việt'),
          for (final topic in <String>[
            'truyện cổ tích thiếu nhi', 'truyện kể bé ngủ ngon', 'truyện ngụ ngôn',
            'chuyện gia đình trẻ em', 'giáo dục kỹ năng sống', 'truyện vui thiếu nhi',
            'bài học kinh doanh', 'khởi nghiệp kinh doanh', 'quản trị dòng tiền',
            'quản trị nhân sự', 'kỹ năng giao tiếp', 'tâm lý con người',
            'lãnh đạo quản trị', 'marketing bán hàng', 'kinh tế tài chính',
          ])
            ListTile(dense: true, leading: const Icon(Icons.library_music), title: Text(topic),
              trailing: const Icon(Icons.chevron_right), onTap: () => _discoverPodcasts(topic)),
          const Divider(),
          const Text('Hoặc nhập RSS podcast của bạn'),
          const SizedBox(height: 12),
          TextField(controller: podcastFeed, keyboardType: TextInputType.url,
            decoration: const InputDecoration(prefixIcon: Icon(Icons.rss_feed), hintText: 'https://.../podcast.xml', border: OutlineInputBorder())),
          const SizedBox(height: 8),
          FilledButton.icon(icon: const Icon(Icons.podcasts), label: const Text('Mở danh sách tập'),
            onPressed: () {
              final uri = Uri.tryParse(podcastFeed.text.trim());
              if (uri?.scheme != 'https') { ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Nhập link RSS HTTPS hợp lệ'))); return; }
              _showAudio(QuangAudioScreen(title:'Podcast',feedUrl:uri.toString(),embedded:widget.mayHome));
            }),
        ],
        if (section == 3) ...[
          const Text('Radio · Nghe trong QuangTV', style: TextStyle(fontSize: 20, fontWeight: FontWeight.bold)),
          const Text('Chọn đài để nghe ngay, không cần nhập URL.'),
          ListTile(leading: const Icon(Icons.traffic), title: const Text('VOV Giao thông Hà Nội · FM 91'), onTap: () => _openRadio('VOV Giao thông Hà Nội', 'https://play.vovgiaothong.vn/live/gthn/playlist.m3u8')),
          ListTile(leading: const Icon(Icons.traffic), title: const Text('VOV Giao thông TP.HCM'), onTap: () => _openRadio('VOV Giao thông TP.HCM', 'https://play.vovgiaothong.vn/live/gthcm/playlist.m3u8')),
          ListTile(leading: const Icon(Icons.music_note), title: const Text('VOV Sonata · FM 89'), subtitle: const Text('Giao hưởng, jazz, nhạc không lời'), onTap: () => _openRadio('VOV Sonata FM89', 'http://media.kythuatvov.vn:1936/live/VOV89.sdp/playlist.m3u8')),
          ListTile(leading: const Icon(Icons.public), title: const Text('VOV1 · Thời sự'), onTap: () => _openRadio('VOV1', 'https://stream.vovmedia.vn/vov1')),
          ListTile(leading: const Icon(Icons.auto_stories), title: const Text('VOV2 · Văn hóa, đời sống'), onTap: () => _openRadio('VOV2', 'https://stream.vovmedia.vn/vov2')),
          ListTile(leading: const Icon(Icons.music_note), title: const Text('VOV3 · Âm nhạc'), onTap: () => _openRadio('VOV3', 'https://stream.vovmedia.vn/vov3')),
          ListTile(leading: const Icon(Icons.language), title: const Text('VOV5 · Đối ngoại'), onTap: () => _openRadio('VOV5', 'https://stream.vovmedia.vn/vov5')),
          ListTile(leading: const Icon(Icons.water), title: const Text('VOV Giao thông Mê Kông'), onTap: () => _openRadio('VOV Giao thông Mê Kông', 'https://str.vov.gov.vn/vovlive/vovgtMeKong.sdp_aac/playlist.m3u8')),
          ListTile(leading: const Icon(Icons.radio), title: const Text('VOH · FM 99.9'), onTap: () => _openRadio('VOH FM 99.9', 'https://strm.voh.com.vn/radio/channel3/playlist.m3u8')),
          ListTile(leading: const Icon(Icons.radio), title: const Text('VOH · AM 610'), onTap: () => _openRadio('VOH AM 610', 'https://strm.voh.com.vn/radio/channel2/playlist.m3u8')),
          const Divider(),
          const Text('Hoặc nhập nguồn phát radio riêng'),
          const SizedBox(height: 12),
          TextField(controller: radioStream, keyboardType: TextInputType.url,
            decoration: const InputDecoration(prefixIcon: Icon(Icons.radio), hintText: 'https://.../live.mp3', border: OutlineInputBorder())),
          const SizedBox(height: 8),
          FilledButton.icon(icon: const Icon(Icons.play_arrow), label: const Text('Nghe radio'),
            onPressed: () {
              final uri = Uri.tryParse(radioStream.text.trim());
              if (uri?.scheme != 'https') { ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Nhập URL luồng HTTPS hợp lệ'))); return; }
              _showAudio(QuangAudioScreen(title:'Radio',streamUrl:uri.toString(),embedded:widget.mayHome));
            }),
        ],
      ]));
    if (widget.mayHome) {
      return QuangMayShell(section: section, fullscreen: _homeFullscreen, onTask: _mayTask,
        body: _moduleBody(shown,content));
    }
    return Scaffold(
      appBar: AppBar(title: const Text('QuangTV'), actions: [
        IconButton(tooltip: 'Private', icon: const Icon(Icons.lock_outline), onPressed: () async {
          if (!await QuangPrivateSecurity.verify(context) || !context.mounted) return;
          await Navigator.push(context, MaterialPageRoute(builder: (_) => const QuangPrivateScreen()));
        }),
        IconButton(tooltip: 'Cài đặt', icon: const Icon(Icons.settings), onPressed: _showSettings),
      ]),
      body: content,
    );
  }
}
