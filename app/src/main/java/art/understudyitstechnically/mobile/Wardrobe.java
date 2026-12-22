package art.understudyitstechnically.mobile;


import java.io.*;
import static java.lang.Math.*;

/** One private worker per open atlas. RGB bytes on stdin/stdout, no disk or network. */
public final class Wardrobe {
    final int w,h,u;
    final int[] p,g,s;
    Wardrobe(int width,int height,int[] rgb){
        w=width; h=height; u=max(2,min(w,h)/90);
        p=new int[w*h];g=new int[w*h];
        for(int i=0,j=0;i<p.length;i++,j+=3){
            int alpha=rgb[i]>>>24; p[i]=0xff000000|mix(0xffffff,rgb[i],alpha);
            g[i]=PrintEngine.luminance(p[i]);
        }
        s=PrintEngine.integral(g,w,h);
    }
    int idx(int x,int y){return max(0,min(h-1,y))*w+max(0,min(w-1,x));}
    static int clip(int n){return max(0,min(255,n));}
    static int mix(int a,int b,int n){
        n=clip(n);int m=255-n;
        return ((((a>>16&255)*m+(b>>16&255)*n)/255)<<16)|
            ((((a>>8&255)*m+(b>>8&255)*n)/255)<<8)|(((a&255)*m+(b&255)*n)/255);
    }
    static int grit(int x,int y){
        int k=x*391937+y*134775813;k^=k>>>15;k*=0x7feb352d;return k>>>24;
    }
    int[] plate(int n){
        return PrintEngine.render(p,w,h,PrintEngine.Mode.GLOBAL,128,0,100,0,true,false,32,7,n);
    }
    int[] draw(int n){
        if(n<0)return plate(-n);
        int guide; switch(n){
            case 6:guide=23;break;case 7:guide=28;break;case 8:guide=43;break;case 11:guide=9;break;case 12:guide=1;break;case 14:guide=14;break;
            case 22:guide=20;break;case 23:guide=21;break;case 25:guide=2;break;case 30:guide=44;break;case 36:guide=6;break;case 39:guide=10;break;
            case 40:guide=26;break;case 41:guide=22;break;case 43:guide=31;break;case 45:guide=50;break;case 50:guide=24;break;case 56:guide=42;break;
            default:guide=0;break;
        };
        int[] stencil=guide==0?null:plate(guide);
        int[] out=new int[p.length];
        int paper=0xfff4db,ink=0x182e2a,gold=0xf5be50,red=0xb43223;
        int k=max(1,u/4);
        for(int y=0,i=0;y<h;y++)for(int x=0;x<w;x++,i++){
            int q=g[i],a=PrintEngine.mean(s,w,h,x,y,k),b=PrintEngine.mean(s,w,h,x,y,u*2);
            int grad=abs(g[idx(x+k,y)]-g[idx(x-k,y)])+abs(g[idx(x,y+k)]-g[idx(x,y-k)]);
            boolean line=grad>64&&q<=a||b-q>35,mark=guide!=0&&(stencil[i]&255)==0;
            int grain=grit(x,y),shade=clip(q+(q-b)*2+28),v=p[i]&0xffffff;
            int X=x/u,Y=y/u, jitter=grit(X,Y);
            int block=u*(n==49?5:n==43?3:2);
            int tx=x/block,ty=y/block;
            int tile=p[idx(tx*block+block/2,ty*block+block/2)]&0xffffff;
            int warm=mix(0x402019,paper,shade);
            double dx=(x-w*.5)/w,dy=(y-h*.48)/h;
            int c; switch(n){
                case 1:c= line?ink:mix(v,a<70?0x183726:a<140?0xc47732:0xffdb86,145);break;
                case 2:c= shade<107?0:0xffffff;break;
                case 3:c= mix(0,0xffffff,(shade/52)*63);break;
                case 4:c= line||a<49?0:0xffffff;break;
                case 5:c= mix(line?0x715448:mix(v,paper,65),paper,grain/5);break;
                case 6:c= mark?0x24130d:paper;break;
                case 7:c= mark?0x5c331e:mix(warm,paper,178);break;
                case 8:c= mark?0x212124:0xffffff;break;
                case 9:c= line?0x704225:mix(warm,paper,(Y%7==0&&y%u==0)?22:93);break;
                case 10:c= mix(0x282639,0xffffff,244+(q-b)*5-grain/10);break;
                case 11:case 12:case 22:case 30:case 36:case 39:case 40:case 41:case 50:case 56:c= mark?0:0xffffff;break;
                case 13:c= mix(0x060509,0xffffff,(int)(2.2*q-90-300*(dx*dx+dy*dy)));break;
                case 14:c= mark?0x121315:0xfbf4dd;break;
                case 15:c= line?0xffffff:x%(u*4)==0||y%(u*4)==0?0x5aacdd:mix(0x00528b,0x1593ce,q);break;
                case 16:c= line||a<49?0x19152a:((x%u-u/2)*(x%u-u/2)+(y%u-u/2)*(y%u-u/2))<u*u*.09?0xe71c71:a<125?0xffad00:0xffed84;break;
                case 17:c= line||q<50?0x16112a:mix(warm,v,95);break;
                case 18:c= mix(0x101012,0xffffff,q);break;
                case 19:c= b<110?0:0xffffff;break;
                case 20:c= line?0x370455:hue((float)(q*.009+dx+dy),.89f,.99f);break;
                case 21:c= mix(0x062731,0xb3fffa,grad*2+q/4);break;
                case 23:c= mark?0x204733:0xd4ebcb;break;
                case 24:c= mix(0x100e10,0xf8e4c2,grain<q?max(0,q*2-120):10);break;
                case 25:c= mark||b-q>20&&grain<180?0x372820:0xfffbf0;break;
                case 26:c= line?ink:a<70?0x263f52:a<117?0x668d93:a<167?0xdd8656:paper;break;
                case 27:c= mix(0x231c17,0xe8a54e,grad*2+grain/5);break;
                case 28:c= mix((v&0xe0e0e0),paper,min(220,grain/3+((y+grit(X,0)/7)%(u*10)<k?115:0)));break;
                case 29:c= line||a<65?0x46201c:a<135?red:paper;break;
                case 31:c= q<74?0x034455:g[idx(x+k,y-k)]<130?0x079493:a<188?0xf38225:paper;break;
                case 32:c= mix(p[idx(x+(jitter%5-2)*u/2,y)],jitter<100?red:paper,grain/3);break;
                case 33:c= line?0x121020:mix(0x22152d,hue((float)(dx+dy+.15*sin(y/(double)u)),1f,1f),shade+grain/4);break;
                case 34:c= mix(mix(0x213660,paper,q*2+grain/4),0xf04f45,200-g[idx(x+2*k,y+k)]+grain/5);break;
                case 35:c= mix(0x211035,0xff98b2,q+(int)(16*cos(450*hypot(dx,dy))));break;
                case 37:c= mix(0x080707,0xffffff,grad+(a-q)*8+grain/12);break;
                case 38:c= mix(0x481805,0xffcf83,shade+(int)(10*sin(y*.8+sin(x*.03)))-grain/14);break;
                case 42:c= line||a>=118?0:0xffffff;break;
                case 43:c= mark?0x110f23:mix(tile,hue(grit(tx,ty)/255f,.92f,.99f),115);break;
                case 44:c= x%block<k||y%block<k?0xf5cd98:mix(tile,0xb36730,45);break;
                case 45:c= mark?0x2b160e:mix(warm,paper,100);break;
                case 46:c= line?gold:mix(0x101b49,0xf9c266,shade);break;
                case 47:c= line?0x491412:mix(v,0xffab48,80);break;
                case 48:c= line?0x080e16:mix(0x19181b,gold,a/42*46);break;
                case 49:c= mix(tile,p[idx(tx*block+(x%block>y%block?block:0),ty*block+(x%block>y%block?0:block))],165);break;
                case 51:c= 0xfffdf5;break;
                case 52:c= (p[idx(x+(grit(Y,0)%7-3)*k,y)]&0xff0000)|(v&0xff00)|(p[idx(x-u,y)]&255);break;
                case 53:c= shade+grain/3<155?0:0xffffff;break;
                case 54:c= mix(0x161621,0xffffff,(int)(1.8*a)-75+(grain-128)/4);break;
                case 55:c= mix(0x011220,0x8ff9f9,255-q);break;
                case 57:c= mix(0xffffff,0x223344,60-q/3);break;
                default: throw new IllegalArgumentException();
            };
            out[i]=0xff000000|c; if(x==0 && Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
        }

        if(n==51) for(int y=0;y<h;y+=2*u)for(int x=0;x<w;x+=u){
            int glyph=GLYPHS[g[idx(x,y)]*9/256];
            for(int j=0;j<2*u && y+j<h;j++)for(int kx=0;kx<u && x+kx<w;kx++)
                if((glyph & (1<<(14-(j*5/(2*u)*3+kx*3/u))))!=0)out[idx(x+kx,y+j)]=0xff000000;
        }
        if(n==57)for(int i=0;i<26000;i++){
            int x=(grit(i,3)*256+grit(i,11))*w/65536,y=(grit(4,i)*256+grit(97,i))*h/65536;
            int dx=(grit(i,9)-128)*u/13,dy=(grit(5,i)-128)*u/13;
            if(g[idx(x,y)]<115&&g[idx(x+dx,y+dy)]<115&&g[idx(x+dx/2,y+dy/2)]<125){
                int steps=max(1,max(abs(dx),abs(dy)));
                for(int t=0;t<=steps;t++){int at=idx(x+t*dx/steps,y+t*dy/steps);out[at]=0xff000000|mix(out[at],0x0a1019,95);}
            }
        }
        return out;
    }
    static final int[] GLYPHS={0x7bef,0x52d5,0x5f7d,0x7bed,0x05d0,0x0e38,0x0410,0x0010,0};
    static int hue(float h,float s,float v){
        float f=(h-(float)floor(h))*6;
        int i=(int)f; float a=f-i;
        int p=Math.round(255*v*(1-s)), q=Math.round(255*v*(1-s*a)), t=Math.round(255*v*(1-s*(1-a))), b=Math.round(255*v);
        switch(i%6){
            case 0:return b<<16|t<<8|p;case 1:return q<<16|b<<8|p;
            case 2:return p<<16|b<<8|t;case 3:return p<<16|q<<8|b;
            case 4:return t<<16|p<<8|b;default:return b<<16|p<<8|q;
        }
    }
    static int[] ink(int[] art,int w,int h,int cutoff,int[] learned){
        return mapInk(art,w,h,cutoff,learned,false);
    }
    static int[] mapInk(int[] art,int w,int h,int cutoff,int[] learned,boolean bins){
        int[] values=new int[art.length],hist=new int[256];
        for(int i=0;i<art.length;i++)hist[values[i]=PrintEngine.luminance(art[i])]++;
        int lo=0,hi=255,a=art.length/400,b=a;
        while(lo<255&&hist[lo]<=a)a-=hist[lo++];
        while(hi>0&&hist[hi]<=b)b-=hist[hi--];
        if(hi>lo)for(int i=0;i<values.length;i++)values[i]=clip((values[i]-lo)*255/(hi-lo));
        int[] nearby=values.clone();
        if(learned!=null){
            if(learned.length!=256)throw new IllegalArgumentException();
            int radius=max(1,min(w,h)/90);
            for(int pass=0;pass<3;pass++){
                int[] sums=PrintEngine.integral(nearby,w,h);
                for(int i=0;i<values.length;i++)nearby[i]=PrintEngine.mean(sums,w,h,i%w,i/w,radius);
            }
        }
        for(int i=0;i<values.length;i++){
            int v=values[i],bin=(v/8)*8+min(7,max(0,(v-nearby[i]+32)/8));
            values[i]=bins?bin:(learned==null?v<cutoff:learned[bin]==0)?0xff000000:0xffffffff;
        }
        return values;
    }
}
