package id.iingstd.prolink;
import android.app.*;
import android.os.*;
import android.net.*;
import android.widget.*;
import android.graphics.Color;
import android.text.InputType;
import org.json.JSONObject;
import java.net.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.concurrent.*;
public class MainActivity extends Activity {
 final String base="http://192.168.1.1";
 final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
 EditText user,pass; TextView status,log; Switch auto; Button recover;
 volatile boolean enabled=false; volatile String u="admin",p=""; int bad=0; long last=0;
 Network wifi; String cookie="";
 void say(String s){runOnUiThread(()->{status.setText(s);log.setText(s+"\n"+log.getText().toString().substring(0,Math.min(1800,log.length())));});}
 @Override public void onCreate(Bundle b){super.onCreate(b);
 LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(32,40,32,24);l.setBackgroundColor(Color.BLACK);
 ImageView logo=new ImageView(this);logo.setImageResource(id.iingstd.prolink.R.drawable.logo);l.addView(logo,new LinearLayout.LayoutParams(-1,110));
 TextView title=new TextView(this);title.setText("IING-STD PROLINK\nINTERNET RECOVERY V1");title.setTextSize(24);title.setTextColor(0xff36e4c5);l.addView(title);
 user=new EditText(this);user.setText("admin");user.setSingleLine();l.addView(user);
 pass=new EditText(this);pass.setHint("Password admin Prolink");pass.setInputType(129);l.addView(pass);
 status=new TextView(this);status.setText("Siap");status.setTextSize(22);status.setTextColor(0xff36e4c5);l.addView(status);
 recover=new Button(this);recover.setText("PULIHKAN INTERNET");l.addView(recover);
 auto=new Switch(this);auto.setText("Pemulihan otomatis (saat aplikasi aktif)");l.addView(auto);
 log=new TextView(this);ScrollView scroll=new ScrollView(this);scroll.addView(log);l.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);
 recover.setOnClickListener(v->{capture();if(p.isEmpty()){say("Masukkan password");return;}worker.execute(()->restore());});
 auto.setOnCheckedChangeListener((v,on)->{capture();enabled=on&&!p.isEmpty();if(on&&!enabled){auto.setChecked(false);say("Masukkan password");}});
 worker.scheduleWithFixedDelay(()->{try{if(!enabled)return;wifi=findWifi();if(wifi==null){bad=0;say("Wi-Fi tidak tersedia");return;}if(!routerReachable()){bad=0;say("Router tidak terjangkau");return;}long a=probe();if(a<0||a>1800)bad++;else bad=0;say(a<0?"Internet gagal":"HTTPS "+a+" ms");if(bad>=3&&SystemClock.elapsedRealtime()-last>300000)restore();}catch(Exception e){say("Monitoring gagal");}},0,15,TimeUnit.SECONDS);
 }
 void capture(){u=user.getText().toString().trim();p=pass.getText().toString();}
 Network findWifi(){ConnectivityManager cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);for(Network n:cm.getAllNetworks()){NetworkCapabilities c=cm.getNetworkCapabilities(n);if(c!=null&&c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))return n;}return null;}
 HttpURLConnection conn(String url)throws Exception{HttpURLConnection c=(HttpURLConnection)wifi.openConnection(new URL(url));c.setConnectTimeout(5000);c.setReadTimeout(8000);c.setInstanceFollowRedirects(false);return c;}
 boolean routerReachable(){try{HttpURLConnection c=conn(base+"/");try{return c.getResponseCode()>0;}finally{c.disconnect();}}catch(Exception e){return false;}}
 long probe(){for(String url:new String[]{"https://www.google.com/generate_204","https://cp.cloudflare.com/generate_204"})try{long t=SystemClock.elapsedRealtime();HttpURLConnection c=conn(url);try{if(c.getResponseCode()==204)return SystemClock.elapsedRealtime()-t;}finally{c.disconnect();}}catch(Exception e){}return -1;}
 String request(String path,String body,boolean login)throws Exception{HttpURLConnection c=conn(base+path);try{if(!cookie.isEmpty())c.setRequestProperty("Cookie",cookie);c.setRequestProperty("X-Requested-With","XMLHttpRequest");c.setRequestProperty("Referer",base+"/index.html");if(body!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");try(OutputStream o=c.getOutputStream()){o.write(body.getBytes("UTF-8"));}}if(login){for(java.util.Map.Entry<String,java.util.List<String>> h:c.getHeaderFields().entrySet())if("Set-Cookie".equalsIgnoreCase(h.getKey()))for(String s:h.getValue())if(s.startsWith("qSessId="))cookie=s.split(";",2)[0];}try(InputStream i=c.getInputStream();ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=i.read(b))!=-1)o.write(b,0,n);return o.toString("UTF-8");}}finally{c.disconnect();}}
 void login()throws Exception{cookie="";StringBuilder h=new StringBuilder();for(byte b:MessageDigest.getInstance("MD5").digest(p.getBytes("UTF-8")))h.append(String.format("%02x",b&255));JSONObject j=new JSONObject(request("/login.cgi","uname="+URLEncoder.encode(u,"UTF-8")+"&passwd="+h,true));if(j.optBoolean("login_fail")||!cookie.startsWith("qSessId="))throw new IOException("Login gagal");cookie+="; DWRLOGGEDID="+cookie.substring(8)+"; DWRLOGGEDUSER="+u+"; DWRLOGGEDTIMEOUT="+j.getInt("remain");}
 boolean action(int mode)throws Exception{String token=request("/data.ria?token=1",null,false).trim();if(!token.matches("[a-zA-Z0-9_-]+"))throw new IOException("Token gagal");JSONObject j=new JSONObject();j.put("CfgType","bm_connect_wwan");j.put("bm_connect_action",mode);j.put("authID",token);return "Done".equals(new JSONObject(request("/webpost.cgi",j.toString(),false)).optString("cmd_status"));}
 void restore(){if(last!=0&&SystemClock.elapsedRealtime()-last<300000){say("Jeda pemulihan 5 menit");return;}wifi=findWifi();if(wifi==null){say("Sambungkan Wi-Fi Prolink");return;}try{login();say("Login OK");last=SystemClock.elapsedRealtime();try{say(action(2)?"Disconnect OK":"Disconnect belum terkonfirmasi");}catch(Exception e){say("Disconnect belum terkonfirmasi");}Thread.sleep(8000);boolean ok=false;for(int i=0;i<3&&!ok;i++){try{ok=action(0);}catch(Exception e){try{login();}catch(Exception ignored){}}if(!ok)Thread.sleep(5000);}if(!ok){say("Connect gagal: buka admin router");return;}say("Connect OK, verifikasi");Thread.sleep(30000);long a=probe();say(a>=0?"Internet pulih: "+a+" ms":"Connect OK, internet belum pulih");bad=0;}catch(Exception e){say("Recovery gagal: periksa login/router");}}
 @Override protected void onDestroy(){enabled=false;worker.shutdown();super.onDestroy();}
}
