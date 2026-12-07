package com.example.rokidkeyboardbridge;
/** Map an attachment point through the same bitmap mesh as the visible face. No allocation. */
final class MeshAttachment {
 static void map(float[] mesh,int cols,int rows,float width,float height,float x,float y,float[] out,int offset){
  if(mesh==null||cols<1||rows<1||width<=0||height<=0||mesh.length<(cols+1)*(rows+1)*2){out[offset]=x;out[offset+1]=y;return;}
  float gx=Math.max(0,Math.min(cols,x/width*cols)),gy=Math.max(0,Math.min(rows,y/height*rows));
  int col=Math.min(cols-1,(int)gx),row=Math.min(rows-1,(int)gy);float u=gx-col,v=gy-row;
  int a=(row*(cols+1)+col)*2,b=a+2,c=a+(cols+1)*2,d=c+2;
  for(int axis=0;axis<2;axis++)out[offset+axis]=(mesh[a+axis]*(1-u)+mesh[b+axis]*u)*(1-v)+(mesh[c+axis]*(1-u)+mesh[d+axis]*u)*v;
 }
}
