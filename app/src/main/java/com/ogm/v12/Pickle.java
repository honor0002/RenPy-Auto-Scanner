package com.ogm.v12;
import java.util.*;import java.io.*;import java.nio.charset.StandardCharsets;
final class Pickle {
 static final class Obj {String type;Object args,state;Obj(String t,Object a){type=t;args=a;}Object get(String k){if(state instanceof Map)return ((Map<?,?>)state).get(k);if(state instanceof List)for(Object x:(List<?>)state)if(x instanceof Map&&((Map<?,?>)x).containsKey(k))return ((Map<?,?>)x).get(k);return null;}}
 static final class Global {String name;Global(String n){name=n;}}
 final byte[] b;int p=0;final ArrayList<Object>s=new ArrayList<>();final Map<Integer,Object> memo=new HashMap<>();final Object MARK=new Object();Pickle(byte[] b){this.b=b;}
 int u()throws IOException{if(p>=b.length)throw new EOFException();return b[p++]&255;}
 int i()throws IOException{return u()|u()<<8|u()<<16|u()<<24;}long q()throws IOException{return (i()&0xffffffffL)|((long)i()<<32);}
 byte[] bytes(long n)throws IOException{if(n<0||n>b.length-p)throw new IOException("pickle length");byte[] x=Arrays.copyOfRange(b,p,p+(int)n);p+=(int)n;return x;}
 String str(long n)throws IOException{return new String(bytes(n),StandardCharsets.UTF_8);}String line()throws IOException{int a=p;while(u()!=10){}return new String(b,a,p-a-1,StandardCharsets.UTF_8);}
 Object pop(){return s.remove(s.size()-1);}Object top(){return s.get(s.size()-1);}void push(Object x){s.add(x);}List<Object> mark(){int j=s.lastIndexOf(MARK);if(j<0)throw new IllegalStateException("mark");List<Object> a=new ArrayList<>(s.subList(j+1,s.size()));s.subList(j,s.size()).clear();return a;}
 List<Object> tuple(int n){List<Object>a=new ArrayList<>(s.subList(s.size()-n,s.size()));s.subList(s.size()-n,s.size()).clear();return a;}
 @SuppressWarnings("unchecked") void append(Object x,List<Object>a){if(x instanceof List)((List<Object>)x).addAll(a);}
 @SuppressWarnings("unchecked") void pairs(Object x,List<Object>a){if(x instanceof Map){Map<Object,Object> m=(Map<Object,Object>)x;for(int j=0;j+1<a.size();j+=2){Object k=a.get(j);if(k instanceof byte[])k=new String((byte[])k,StandardCharsets.UTF_8);if(k instanceof String||k instanceof Number||k instanceof Boolean||k==null)m.put(k,a.get(j+1));}}}
 Object instance(Object g,Object a){String t=g instanceof Global?((Global)g).name:"unknown";if((t.equals("__builtin__.bytes")||t.equals("builtins.bytes"))&&a instanceof List&&((List<?>)a).isEmpty())return new byte[0];if(t.equals("_codecs.encode")&&a instanceof List){List<?> args=(List<?>)a;if(args.size()==2&&args.get(0) instanceof String&&("latin1".equals(args.get(1))||"latin-1".equals(args.get(1))))return ((String)args.get(0)).getBytes(StandardCharsets.ISO_8859_1);}return new Obj(t,a);}
 Object longNum(byte[] b)throws IOException{if(b.length==0)return 0L;if(b.length>8)throw new IOException("large integer");long n=0;for(int j=0;j<b.length;j++)n|=(long)(b[j]&255)<<(j*8);if(b.length<8&&(b[b.length-1]&128)!=0)n|=(-1L)<<(b.length*8);return n;}
 Object parse()throws IOException{try{int steps=0;while(p<b.length){if(++steps>2_000_000||s.size()>100000||memo.size()>500000)throw new IOException("pickle limits");int op=u();switch(op){
 case 0x80:u();break;case 0x95:q();break;case '.':return pop();case '(':push(MARK);break;case '0':pop();break;case '1':mark();break;case '2':push(top());break;
 case 'N':push(null);break;case 0x88:push(true);break;case 0x89:push(false);break;case 'K':push(u());break;case 'M':push(u()|u()<<8);break;case 'J':push(i());break;case 'I':case 'L':case 'F':push(line());break;case 'G':push(Double.longBitsToDouble(Long.reverseBytes(q())));break;case 0x8a:push(longNum(bytes(u())));break;case 0x8b:push(longNum(bytes(i())));break;
 case 'X':case 'T':push(str(i()));break;case 0x8c:case 'U':push(str(u()));break;case 0x8d:push(str(q()));break;case 'V':case 'S':push(line());break;case 'B':push(bytes(i()));break;case 'C':push(bytes(u()));break;case 0x8e:case 0x96:push(bytes(q()));break;
 case ']':case ')':case 0x8f:push(new ArrayList<>());break;case '}':push(new LinkedHashMap<>());break;case 'l':case 't':case 0x91:push(mark());break;case 'd':{List<Object>a=mark();Map<Object,Object>m=new LinkedHashMap<>();pairs(m,a);push(m);break;}
 case 0x85:push(tuple(1));break;case 0x86:push(tuple(2));break;case 0x87:push(tuple(3));break;case 'a':{Object x=pop();append(top(),Collections.singletonList(x));break;}case 'e':case 0x90:{List<Object>a=mark();append(top(),a);break;}case 's':{List<Object>a=tuple(2);pairs(top(),a);break;}case 'u':{List<Object>a=mark();pairs(top(),a);break;}
 case 'c':push(new Global(line()+"."+line()));break;case 0x93:{Object name=pop(),mod=pop();push(new Global(mod+"."+name));break;}
 case 0x81:case 'R':{Object a=pop(),g=pop();push(instance(g,a));break;}case 0x92:{Object kw=pop(),a=pop(),g=pop();push(instance(g,Arrays.asList(a,kw)));break;}case 'b':{Object v=pop(),x=top();if(x instanceof Obj)((Obj)x).state=v;break;}case 'i':{Global g=new Global(line()+"."+line());push(instance(g,mark()));break;}case 'o':{List<Object>a=mark();push(instance(a.remove(0),a));break;}
 case 'q':memo.put(u(),top());break;case 'r':memo.put(i(),top());break;case 'p':memo.put(Integer.parseInt(line()),top());break;case 0x94:memo.put(memo.size(),top());break;case 'h':push(memo.get(u()));break;case 'j':push(memo.get(i()));break;case 'g':push(memo.get(Integer.parseInt(line())));break;
 default:throw new IOException("Desteklenmeyen pickle opcode: "+Integer.toHexString(op));
 }}throw new IOException("pickle stop missing");}catch(RuntimeException e){throw new IOException("Geçersiz pickle",e);}}
}
