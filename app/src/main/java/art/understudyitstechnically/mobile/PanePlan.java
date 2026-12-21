package art.understudyitstechnically.mobile;

import java.util.Arrays;

/** One front-to-back label per ink pixel. Label 0 means clear. */
public final class PanePlan {
    public final int width,height,count;
    public final int[] totals;
    private final byte[] id;
    private static final int[] colors={0xffb21f49,0xffdf6a17,0xff947409,0xff548514,0xff038154,0xff008891,0xff2468b2,0xff4938c0,0xff8c35b0,0xffc33384};
    public PanePlan(int w,int h,int[] art,int[] photo,boolean inverse,int panes,boolean groups,boolean reverse){
        if(w<1||h<1||(long)w*h!=art.length||photo.length!=art.length||panes<2||panes>10)
            throw new IllegalArgumentException("Invalid pane setup");
        width=w;height=h;count=panes;totals=new int[count];id=new byte[art.length];
        int[] hist=new int[256];int ink=0;
        for(int i=0;i<art.length;i++){
            int v=PrintEngine.luminance(art[i]);
            if((inverse?255-v:v)<128){id[i]=-1;hist[PrintEngine.luminance(photo[i])]++;ink++;}
        }
        int[] lut=new int[256];long cumulative=0;
        for(int v=0;v<256;v++){
            int rank=(int)Math.min(count-1,(2*cumulative+hist[v])*count/(2*Math.max(1L,ink)));
            lut[v]=reverse?count-rank:rank+1;cumulative+=hist[v];
        }
        int[] q=groups?new int[art.length]:null;
        for(int i=0;i<id.length;i++){
            if(id[i]!=-1)continue;
            if(!groups){assign(i,lut[PrintEngine.luminance(photo[i])]);continue;}
            q[0]=i;id[i]=-2;int n=1;long sum=0;
            for(int k=0;k<n;k++){
                int pos=q[k],x=pos%w,y=pos/w;sum+=PrintEngine.luminance(photo[pos]);
                for(int b=Math.max(0,y-1);b<=Math.min(h-1,y+1);b++)
                    for(int a=Math.max(0,x-1);a<=Math.min(w-1,x+1);a++){
                        int j=b*w+a;if(id[j]==-1){id[j]=-2;q[n++]=j;}
                    }
            }
            int layer=lut[(int)(sum/n)];
            for(int k=0;k<n;k++)assign(q[k],layer);
        }
    }
    private PanePlan(PanePlan original){
        width=original.width;height=original.height;count=original.count;
        totals=original.totals.clone();id=original.id.clone();
    }
    public PanePlan edited(java.util.List<PaneEdit> moves){
        if(moves.isEmpty())return this;
        PanePlan copy=new PanePlan(this);
        for(PaneEdit move:moves)copy.region(move,true,null);
        return copy;
    }
    public int affected(PaneEdit move){return region(move,false,null);}
    /** A full-size proof with only pixels about to change highlighted. */
    public static final class Proof {
        public final int[] pixels;
        public final int affected;
        private Proof(int[] pixels,int affected){this.pixels=pixels;this.affected=affected;}
    }
    public Proof proof(PaneEdit move){
        int[] pixels=render(move.source);
        return new Proof(pixels,region(move,false,pixels));
    }
    private boolean eligible(int i,PaneEdit m){
        return id[i]!=0&&(m.source==0||id[i]==m.source);
    }
    private int mark(int pos,PaneEdit m,boolean apply,int[] proof){
        int old=id[pos];
        if(old==m.target||!eligible(pos,m))return 0;
        if(apply){totals[old-1]--;assign(pos,m.target);}
        if(proof!=null)proof[pos]=0xffff0088;
        return 1;
    }
    private int region(PaneEdit m,boolean apply,int[] proof){
        if(m.source>count||m.target>count)throw new IllegalArgumentException("Unknown pane");
        if(m.tool==PaneEdit.Tool.ISLAND)return island(m,apply,proof);
        int x0=(int)((long)m.left*width/10000),x1=(int)(((long)m.right*width+9999)/10000);
        int y0=(int)((long)m.top*height/10000),y1=(int)(((long)m.bottom*height+9999)/10000);
        int moved=0;
        if(m.tool==PaneEdit.Tool.BOX){
            for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++)moved+=mark(y*width+x,m,apply,proof);
            return moved;
        }
        // Even-odd scanline fill at pixel centers. Horizontal edges never cross.
        int[] xy=m.points();
        double[] crossings=new double[xy.length/2];
        for(int y=y0;y<y1;y++){
            double line=(y+.5)*10000/height;
            int n=0;
            for(int i=0,j=xy.length-2;i<xy.length;j=i,i+=2){
                int ay=xy[j+1],by=xy[i+1];
                if((ay>line)==(by>line))continue;
                crossings[n++]=(xy[j]+(line-ay)*(xy[i]-xy[j])/(by-ay))*width/10000;
            }
            Arrays.sort(crossings,0,n);
            for(int k=0;k+1<n;k+=2){
                int start=Math.max(0,(int)Math.ceil(crossings[k]-.5));
                int end=Math.min(width,(int)Math.ceil(crossings[k+1]-.5));
                for(int x=start;x<end;x++)moved+=mark(y*width+x,m,apply,proof);
            }
        }
        return moved;
    }
    // An explicit stack avoids recursion on a phone-sized solid region.
    private int island(PaneEdit m,boolean apply,int[] proof){
        int x=Math.min(width-1,(int)((long)m.left*width/10000));
        int y=Math.min(height-1,(int)((long)m.top*height/10000));
        int seed=y*width+x;
        if(!eligible(seed,m))return 0;
        java.util.BitSet seen=new java.util.BitSet(id.length);
        int[] stack=new int[Math.min(256,id.length)];
        stack[0]=seed;seen.set(seed);
        int size=1,moved=0;
        while(size>0){
            int pos=stack[--size];x=pos%width;y=pos/width;
            moved+=mark(pos,m,apply,proof);
            for(int row=Math.max(0,y-1);row<=Math.min(height-1,y+1);row++)
                for(int col=Math.max(0,x-1);col<=Math.min(width-1,x+1);col++){
                    int next=row*width+col;
                    if(seen.get(next)||!eligible(next,m))continue;
                    seen.set(next);
                    if(size==stack.length)stack=Arrays.copyOf(stack,Math.min(id.length,size*2));
                    stack[size++]=next;
                }
        }
        return moved;
    }
    private void assign(int i,int layer){id[i]=(byte)layer;totals[layer-1]++;}
    public int colorFor(int pane){
        if(pane<1||pane>count)throw new IllegalArgumentException("Unknown pane");
        return colors[pane-1];
    }
    public int active(){int n=0;for(int v:totals)if(v>0)n++;return n;}
    public int[] render(int pane){
        if(pane<0||pane>count)throw new IllegalArgumentException("Unknown pane");
        int[] pixels=new int[id.length];
        for(int i=0;i<pixels.length;i++)pixels[i]=id[i]==0?0xffffffff:
            pane==0?colors[id[i]-1]:id[i]==pane?0xff000000:0xffffffff;
        return pixels;
    }
    public int[] stack(int w,int h,int offset){
        if(w<1||h<1||(long)w*h>2000000||Math.abs((long)offset)>w)throw new IllegalArgumentException();
        int[] out=new int[w*h];Arrays.fill(out,0xff0a1522);
        int span=Math.abs(offset);int rw=Math.max(1,w-span);
        for(int y=0;y<h;y++)for(int x=0;x<rw;x++){
            int label=id[(y*height/h)*width+x*width/rw];
            if(label>0){
                int shift=offset>=0?(count-label)*span/(count-1):(label-1)*span/(count-1);
                out[y*w+Math.min(w-1,x+shift)]=0xff98edfa;
            }
        }
        return out;
    }
}
