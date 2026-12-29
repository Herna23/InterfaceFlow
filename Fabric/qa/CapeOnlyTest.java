package ru.codex.inventoryfade;
import java.nio.ByteBuffer;
class CapeOnlyTest {
 public static void main(String[] args){
  var cape=new OwnerCape("qa");
  for(String tag:new String[]{"CapeOnly","Catalog"}){
   var b=ByteBuffer.allocate(43+tag.length()+2*8194);
   b.putInt(0x49464350).put((byte)2).put((byte)2).put((byte)tag.length()).put(("00000000-0000-0000-0000-000000000000"+tag).getBytes());
   for(int i=1;i<=2;i++)b.putShort((short)(100*i)).put(new byte[8192]);
   cape.loadImage(b.array());
   if(cape.wings()!=tag.equals("Catalog"))throw new AssertionError(tag);
  }
  System.out.println("CapeOnly + Catalog PASS");
 }
}
