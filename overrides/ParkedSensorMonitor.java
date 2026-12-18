package app.quangtv.car;

/** Shared by both previews. A missing status is never a parked confirmation. */
public final class ParkedSensorMonitor {
 public interface Backend {
  void connect() throws Exception;
  boolean supported(int type) throws Exception;
  boolean register(int type) throws Exception;
  Sample latest(int type) throws Exception;
  void reset();
 }
 public interface Listener { void changed(); void trace(String key,String value); }
 public static final class Sample {
  public final long timestamp;public final int type; public final float[] floats; public final byte[] bytes;
  public Sample(int type,float[] floats,byte[] bytes){this(type,0,floats,bytes);}
  public Sample(int type,long timestamp,float[] floats,byte[] bytes){this.type=type;this.timestamp=timestamp;this.floats=floats;this.bytes=bytes;}
 }
 private final Backend backend; private final Listener listener;
 private boolean connected,known,restricted=true,moving,stopped=true,polling;
 private final boolean[] registered=new boolean[2];
 private long nextPoll,lastStatus=-1,lastSpeed=-1;
 public ParkedSensorMonitor(Backend backend,Listener listener){this.backend=backend;this.listener=listener;}
 public boolean allowed(){return !stopped&&known&&!restricted&&!moving;}
 public String reason(){return stopped?"stopped":!known?"waiting-for-status":restricted?"restricted":moving?"moving":"parked";}
 public void resume(){stopped=false;nextPoll=0;listener.changed();}
 public void stop(){stopped=true;known=false;restricted=true;moving=false;connected=false;lastStatus=lastSpeed=-1;registered[0]=registered[1]=false;backend.reset();listener.trace("connection","stopped");listener.changed();}
 public void tick(long now){
  if(stopped||now<nextPoll)return;nextPoll=now+1000;
  if(!connected){try{backend.connect();connected=true;listener.trace("connection","ready");}
   catch(Exception e){known=false;restricted=true;listener.trace("connection",e.getClass().getSimpleName());listener.changed();return;}}
  // A failure in optional speed setup must not skip status setup or erase its sample.
  polling=true;
  try { poll(11,0); if(connected)poll(2,1); }
  finally { polling=false; }
  listener.changed();
 }
 private void poll(int type,int index){
  try{
   boolean supported=backend.supported(type);listener.trace("sensor."+type+".supported",String.valueOf(supported));
   if(!supported){registered[index]=false;if(type==11){known=false;restricted=true;}return;}
   if(!registered[index]){registered[index]=backend.register(type);listener.trace("sensor."+type+".registered",String.valueOf(registered[index]));}
   if(!registered[index]){if(type==11){known=false;restricted=true;}return;}
   Sample sample=backend.latest(type);listener.trace("sensor."+type+".latest",sample==null?"missing":"received");
   if(sample!=null){if(sample.timestamp<=0&&(type==11?lastStatus:lastSpeed)>0)return;onEvent(sample.type,sample.timestamp,sample.floats,sample.bytes);}
  }catch(Exception e){registered[index]=false;listener.trace("sensor."+type+".error",e.getClass().getSimpleName());
   if(type==11){known=false;restricted=true;connected=false;backend.reset();registered[0]=registered[1]=false;}}
 }
 public void onEvent(int type,float[] floats,byte[] bytes){onEvent(type,0,floats,bytes);}
 public void onEvent(int type,long timestamp,float[] floats,byte[] bytes){
  if(stopped)return;
  long previous=type==11?lastStatus:lastSpeed;if(timestamp>0&&previous>=timestamp)return;
  if(timestamp>0){if(type==11)lastStatus=timestamp;else if(type==2)lastSpeed=timestamp;}
  if(type==11){known=bytes!=null&&bytes.length>0;int mask=known?bytes[0]&255:-1;restricted=!known||(mask&1)!=0||(mask&~31)!=0;listener.trace("status.mask",String.valueOf(mask));listener.trace("status",known?(restricted?"restricted":"clear"):"empty");}
  else if(type==2){moving=floats==null||floats.length==0||!Float.isFinite(floats[0])||Math.abs(floats[0])>.05f;listener.trace("speed",moving?"moving-or-invalid":"stationary");}
  if(!polling)listener.changed();
 }
}
