package com.ogm.v12;
import java.util.*;
import java.util.regex.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.zip.*;
public final class Analyzer {
 public static final int LIMIT=16*1024*1024;
 public static final class Menu {
  public final List<String> labels; public final int winner;
  Menu(List<String> l,int w){labels=new ArrayList<>(l);winner=w;}
 }
 static final Pattern OPTION=Pattern.compile("^([\"'])(.*?)\\1\\s*:\\s*$");
 static final Pattern CHANGE=Pattern.compile("^\\$?\\s*([A-Za-z_]\\w*(?:\\.[A-Za-z_]\\w*)*)\\s*([+-])=\\s*([0-9]+(?:\\.[0-9]+)?)\\s*$");
 static final Pattern REWARD=Pattern.compile("(?i)(?:^|[._])(?:money|cash|gold|coins?|points?|score|xp|exp|experience|reputation|trust|affection|relationship|friendship|approval|health|energy|karma)(?:$|[._])");
 static String clean(String x){return x.trim().replaceAll("\\s+"," ");}
 public static String norm(String x){return clean(x).toLowerCase(Locale.ROOT);}
 static boolean labelOK(String s){return !s.isEmpty() && s.length()<=180 && !s.matches(".*[\\[\\]{}\\\\].*");}
 static Map<String,Double> reward(String line){
  Matcher m=CHANGE.matcher(line.trim()); if(!m.matches()||!REWARD.matcher(m.group(1)).find())return null;
  double n=Double.parseDouble(m.group(3)); if(!Double.isFinite(n)||n>1e9)return null;
  Map<String,Double> r=new HashMap<>();r.put(m.group(1),m.group(2).equals("+")?n:-n);return r;
 }
 static boolean addCode(Map<String,Double> v,String code){for(String s:code.split("\\r?\\n")){s=s.trim();if(s.isEmpty()||s.equals("pass")||s.startsWith("#"))continue;Map<String,Double> r=reward(s);if(r==null)return false;r.forEach((k,n)->v.merge(k,n,Double::sum));}return true;}
 static Menu decide(List<String> l,List<Map<String,Double>> effects){
  if(l.size()<2||l.size()>12||l.size()!=effects.size())return null;
  Set<String> keys=new HashSet<>(),names=new HashSet<>();for(String s:l)if(!labelOK(s)||!names.add(norm(s)))return null;
  for(Map<String,Double> e:effects){if(e==null)return null;keys.addAll(e.keySet());}if(keys.isEmpty())return null;
  for(int i=0;i<l.size();i++){boolean wins=true;for(int j=0;j<l.size()&&wins;j++){if(i==j)continue;boolean better=false;for(String k:keys){double a=effects.get(i).getOrDefault(k,0d),b=effects.get(j).getOrDefault(k,0d);if(a<b){wins=false;break;}if(a>b)better=true;}if(!better)wins=false;}if(wins)return new Menu(l,i);}return null;
 }
 static int indent(String s){int n=0;for(char c:s.toCharArray()){if(c==' ')n++;else if(c=='\t')n+=4;else break;}return n;}
 public static List<Menu> source(String src){
  List<Menu> out=new ArrayList<>();String[] a=src.split("\\r?\\n");
  for(int i=0;i<a.length;i++){if(!a[i].trim().matches("menu(?:\\s+[A-Za-z_]\\w*)?\\s*:"))continue;
   int base=indent(a[i]),opt=-1;boolean valid=true;List<String> labels=new ArrayList<>();List<Map<String,Double>> effects=new ArrayList<>();Map<String,Double> cur=null;
   for(int j=i+1;j<a.length;j++){String s=a[j].trim();if(s.isEmpty()||s.startsWith("#"))continue;int in=indent(a[j]);if(in<=base)break;if(opt<0)opt=in;
    if(in==opt){Matcher m=OPTION.matcher(s);if(!m.matches()){valid=false;break;}labels.add(m.group(2));cur=new HashMap<>();effects.add(cur);}
    else if(cur==null||!addCode(cur,s)){valid=false;break;}
   }if(valid){Menu m=decide(labels,effects);if(m!=null)out.add(m);}
  }return out;
 }
 public static byte[] read(InputStream in,int max)throws IOException{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(o.size()+n>max)throw new IOException("Dosya sınırı");o.write(b,0,n);}return o.toByteArray();}
 public static byte[] inflate(byte[] b,int off,int len)throws IOException{try(InputStream in=new InflaterInputStream(new ByteArrayInputStream(b,off,len))){return read(in,LIMIT);}}
 static int le(byte[] b,int i){return (b[i]&255)|((b[i+1]&255)<<8)|((b[i+2]&255)<<16)|((b[i+3]&255)<<24);}
 public static List<Menu> compiled(byte[] b)throws IOException{
  byte[] raw=null;if(b.length>=10&&new String(b,0,10,StandardCharsets.US_ASCII).equals("RENPY RPC2")){
   for(int p=10;p+12<=b.length;p+=12){int slot=le(b,p),off=le(b,p+4),len=le(b,p+8);if(slot==0)break;if(slot==1){if(off<0||len<0||(long)off+len>b.length)throw new IOException("RPYC sınırı");raw=inflate(b,off,len);break;}}
  }else raw=inflate(b,0,b.length);if(raw==null)throw new IOException("RPYC slot yok");
  Object root=new Pickle(raw).parse();List<Menu> out=new ArrayList<>();walk(root,new IdentityHashMap<>(),out,0);return out;
 }
 static void walk(Object x,IdentityHashMap<Object,Boolean> seen,List<Menu> out,int d){if(x==null||d>180||seen.put(x,true)!=null)return;
  if(x instanceof Pickle.Obj){Pickle.Obj o=(Pickle.Obj)x;if(o.type.equals("renpy.ast.Menu")){Menu m=astMenu(o);if(m!=null)out.add(m);}walk(o.state,seen,out,d+1);walk(o.args,seen,out,d+1);}
  else if(x instanceof Map){for(Object v:((Map<?,?>)x).values())walk(v,seen,out,d+1);}else if(x instanceof List){for(Object v:(List<?>)x)walk(v,seen,out,d+1);}
 }
 static Menu astMenu(Pickle.Obj o){Object raw=o.get("items");if(!(raw instanceof List))return null;List<String> l=new ArrayList<>();List<Map<String,Double>> e=new ArrayList<>();
  for(Object it:(List<?>)raw){if(!(it instanceof List))return null;List<?> a=(List<?>)it;if(a.size()!=3||!(a.get(0) instanceof String)||!(a.get(2) instanceof List))return null;
   Object c=a.get(1);if(c!=null&&!"True".equals(c.toString())&&!Boolean.TRUE.equals(c))return null;
   Map<String,Double> v=new HashMap<>();for(Object n:(List<?>)a.get(2)){if(!(n instanceof Pickle.Obj))return null;Pickle.Obj node=(Pickle.Obj)n;
    if(node.type.equals("renpy.ast.Pass"))continue;if(!node.type.equals("renpy.ast.Python"))return null;Object code=node.get("code");if(!(code instanceof Pickle.Obj))return null;Object src=((Pickle.Obj)code).get("source");if(!(src instanceof String)) {Object state=((Pickle.Obj)code).state;if(state instanceof List){List<?> st=(List<?>)state; if(st.size()>1&&st.get(1) instanceof String)src=st.get(1);}}if(!(src instanceof String)||!addCode(v,(String)src))return null;
   }l.add((String)a.get(0));e.add(v);
  }return decide(l,e);
 }
}
