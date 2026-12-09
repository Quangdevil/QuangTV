package app.tvviewer.player;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
public final class ConnectorTest {
 public static void main(String[] args) throws Exception {
  AtomicInteger calls=new AtomicInteger();
  try(ServerSocket upstream=new ServerSocket(0,1,InetAddress.getLoopbackAddress())){
   Thread server=new Thread(()->{try(Socket peer=upstream.accept()){StringBuilder headers=new StringBuilder();int b;while((b=peer.getInputStream().read())>=0){headers.append((char)b);if(headers.toString().endsWith("\r\n\r\n"))break;}peer.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nOK".getBytes(StandardCharsets.US_ASCII));}catch(IOException e){throw new RuntimeException(e);}});server.setDaemon(true);server.start();
   try(QuangProxyRelay relay=new QuangProxyRelay("http","not-resolvable.invalid",upstream.getLocalPort(),"","",(socket,host,port)->{calls.incrementAndGet();if(!host.equals("not-resolvable.invalid"))throw new AssertionError();socket.connect(new InetSocketAddress("127.0.0.1",port),2000);})){
    HttpURLConnection request=(HttpURLConnection)new URL("http://fixture.invalid/").openConnection(relay.javaProxy());request.setReadTimeout(3000);if(request.getResponseCode()!=200)throw new AssertionError();request.disconnect();if(calls.get()!=1)throw new AssertionError("Custom connector not used");
   }
  }
  try(QuangProxyRelay relay=new QuangProxyRelay("http","127.0.0.1",9,"","",(socket,host,port)->{throw new IOException("PHYSICAL_PROXY_ROUTE_FAILED");})){
   HttpURLConnection request=(HttpURLConnection)new URL("http://fixture.invalid/").openConnection(relay.javaProxy());request.setReadTimeout(3000);if(request.getResponseCode()!=502)throw new AssertionError("Failed route fell back");request.disconnect();
  }
  System.out.println("Proxy connector: custom route/DNS and failure without fallback passed");
 }
}
