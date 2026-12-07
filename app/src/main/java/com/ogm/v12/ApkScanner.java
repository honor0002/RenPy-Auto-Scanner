package com.ogm.v12;
import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;import java.util.zip.*;
final class ApkScanner {
 static final class Result {int source,compiled,archives,failed;List<Analyzer.Menu> menus=new ArrayList<>();}
 static Result scan(String[] paths){Result r=new Result();long total=0;for(String path:paths){try(ZipFile z=new ZipFile(path)){Enumeration<? extends ZipEntry> en=z.entries();while(en.hasMoreElements()){ZipEntry e=en.nextElement();String n=e.getName().toLowerCase(Locale.ROOT);if(!n.startsWith("assets/")||e.isDirectory())continue;if(n.endsWith(".rpa")){r.archives++;try{RpaScanner.scan(z,e,r);}catch(Exception ex){r.failed++;}continue;}if(!n.endsWith(".rpy")&&!n.endsWith(".rpyc"))continue;
 if(n.endsWith(".rpyc"))r.compiled++;else r.source++;if(e.getSize()>Analyzer.LIMIT||total>128L*1024*1024){r.failed++;continue;}try(InputStream in=z.getInputStream(e)){byte[] b=Analyzer.read(in,Analyzer.LIMIT);total+=b.length;r.menus.addAll(n.endsWith(".rpyc")?Analyzer.compiled(b):Analyzer.source(new String(b,StandardCharsets.UTF_8)));}catch(Exception ex){r.failed++;}
 if(r.menus.size()>5000)break;
 }}catch(Exception e){r.failed++;}}return r;}
}
