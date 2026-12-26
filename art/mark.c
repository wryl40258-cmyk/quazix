#include <stdio.h>
#include <stdlib.h>
#include <math.h>
#include <string.h>
typedef float F;
static F cl(F x,F a,F b){return x<a?a:x>b?b:x;}
static F ss(F a,F b,F x){x=cl((x-a)/(b-a),0,1);return x*x*(3-2*x);}
static F h(int x,int y){unsigned n=x*374761393u+y*668265263u;n=(n^(n>>13))*1274126177u;return ((n^(n>>16))&0xffffff)/16777215.f;}
static F ns(F x,F y){int i=floorf(x),j=floorf(y);F u=x-i,v=y-j;u=u*u*(3-2*u);v=v*v*(3-2*v);
 return (h(i,j)*(1-u)+h(i+1,j)*u)*(1-v)+(h(i,j+1)*(1-u)+h(i+1,j+1)*u)*v;}
#define R 0.40f
static F tri(F x,F y,const F p[3][2]){F d=1e9,s=1e9;int in=1;for(int i=0;i<3;i++){F ax=p[i][0],ay=p[i][1],bx=p[(i+1)%3][0]-ax,by=p[(i+1)%3][1]-ay,qx=x-ax,qy=y-ay;
 F t=cl((qx*bx+qy*by)/(bx*bx+by*by),0,1);F ex=qx-t*bx,ey=qy-t*by;d=fminf(d,sqrtf(ex*ex+ey*ey));if(bx*qy-by*qx<0)in=0;}(void)s;return in?-d:d;}
static F sd(F x,F y){F c=sqrtf(x*x+y*y)-R;F e=.055f,hh=R/2;F qx=fabsf(x+hh)-hh+e,qy=fabsf(y-hh)-hh+e;
 F b=sqrtf(powf(fmaxf(qx,0),2)+powf(fmaxf(qy,0),2))+fminf(fmaxf(qx,qy),0)-e;return fminf(c,b);}
static void ramp(F t,F*o){/* deep crimson -> orange -> gold -> white */
 static const F c[5][3]={{.10f,.004f,.012f},{.75f,.045f,.02f},{1.6f,.36f,.03f},{2.2f,1.15f,.32f},{2.7f,2.4f,1.9f}};
 t=cl(t,0,1)*4;int i=t>=4?3:(int)t;F f=t-i;for(int k=0;k<3;k++)o[k]=c[i][k]*(1-f)+c[i+1][k]*f;}
int main(int a,char**v){int N=atoi(v[1]);int bg=atoi(v[2]);F zoom=atof(v[3]);int S=3;unsigned char*o=malloc(N*N*4);
 F th=-0.36f,ct=cosf(th),st=sinf(th);
 for(int j=0;j<N;j++)for(int i=0;i<N;i++){F A[4]={0};for(int s=0;s<S*S;s++){
  F x=((i+(s%S+.5f)/S)/N*2-1)/zoom,y=((j+(s/S+.5f)/S)/N*2-1)/zoom;F c[3]={0};
  F r=sqrtf(x*x+y*y);
  if(bg){F g=expf(-r*r*2.2f);c[0]=.0022f+.017f*g;c[1]=.0012f+.0018f*g;c[2]=.0026f+.0022f*g;}
  F d=sd(x,y);F ang=atan2f(y,x);
  F side=.5f+.5f*cosf(ang-3.6f); /* hot side upper-left */
  if(d>0){ /* halo + lensed ring */
   F ring=expf(-powf((d-.030f)/.017f,2))*(.45f+.62f*side);
   F body=ss(0,.012f,d)*expf(-d/.050f)*(.42f+.4f*side)*(.8f+.4f*ns(ang*9+20,d*60));
   F gl=expf(-d/.13f)*.17f*(.5f+side);
   F q[3];ramp(cl(ring+body,0,1),q);F w=cl(ring*1.2f+body,0,1.3f);for(int k=0;k<3;k++)c[k]+=q[k]*w;
   c[0]+=gl*.75f;c[1]+=gl*.13f;c[2]+=gl*.03f;}
  else for(int k=0;k<3;k++)c[k]=.0006f;
  /* disk */
  F u=x*ct-y*st,w=x*st+y*ct; w-=0.03f;
  F k=.20f,rho=sqrtf(u*u+(w/k)*(w/k)),ph=atan2f(w/k,u);
  F in=R*1.16f,out=.86f;
  F m=ss(in,in+.05f,rho)*(1-ss(.60f,out,rho));
  int front=w>0; F vis=front?1:ss(0,.02f,d);
  if(m>0&&vis>0){F tr=(rho-in)/(out-in);
   F pp=cosf(ph)*1.6f,ps=sinf(ph)*1.6f;F st1=ns(rho*70+pp,ps+rho*4+40)*.6f+ns(rho*170+pp,ps+90)*.4f;
   F dop=.5f-.5f*cosf(ph); /* left hot */
   F heat=cl((1.05f-tr*.95f)*(.55f+.62f*dop)*(.62f+.62f*st1),0,1);
   F q[3];ramp(heat,q);F al=cl(m*vis*(.55f+heat),0,1);
   for(int z=0;z<3;z++)c[z]=c[z]*(1-al)+q[z]*al*1.12f;}
  /* disk glow */
  F e=fabsf(w)*4.2f;F gg=expf(-e*e*3)*expf(-u*u*2.0f)*.13f*(d>0?1:0);c[0]+=gg*1.0f;c[1]+=gg*.25f;c[2]+=gg*.05f;
  F L=0;for(int z=0;z<3;z++){c[z]=1-expf(-c[z]*1.35f);c[z]=powf(c[z],1/2.2f);L=fmaxf(L,c[z]);}
  F al=bg?1:(d<0?1:cl(L*1.05f,0,1));
  for(int z=0;z<3;z++)A[z]+=bg?c[z]:cl(c[z]/fmaxf(al,1e-3f),0,1)*al;A[3]+=al;}
  F al=A[3]/(S*S);for(int z=0;z<3;z++)o[(j*N+i)*4+z]=cl((bg||al<1e-3?A[z]/(S*S):A[z]/A[3])*255+h(i+z*9,j)-.5f,0,255);o[(j*N+i)*4+3]=al*255+.5f;}
 fwrite(o,1,N*N*4,stdout);}
