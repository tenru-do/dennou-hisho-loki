package com.example.rokidkeyboardbridge;
/** Local brow tension and restrained eyelid/mouth compression. Head outline remains fixed. */
final class StrainFaceMotion {
 static void mesh(float[] out,int cols,int rows,float width,float height,long elapsed){
  float strength=ExpressiveReactionMotion.envelope(elapsed);
  for(int r=0;r<=rows;r++)for(int c=0;c<=cols;c++){
   float u=c/(float)cols,v=r/(float)rows,dx=0,dy=0;
   float brow=Math.max(0,1-Math.abs(v-.38f)/.09f);
   float inner=Math.max(0,1-Math.abs(u-.5f)/.23f);
   float eyes=Math.max(0,1-Math.abs(v-.48f)/.08f)*Math.max(0,1-Math.abs(u-.5f)/.34f);
   float mouth=Math.max(0,1-Math.abs(v-.78f)/.07f)*Math.max(0,1-Math.abs(u-.5f)/.23f);
   dx=(.5f-u)*.045f*brow*inner*strength;
   dy=(.022f*brow*inner+(.48f-v)*.16f*eyes+(.78f-v)*.22f*mouth)*strength;
   int i=(r*(cols+1)+c)*2;out[i]=(u+dx)*width;out[i+1]=(v+dy)*height;
  }
 }
}
