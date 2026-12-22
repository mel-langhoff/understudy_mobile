package art.understudyitstechnically.mobile;
final class Region {
    // A binary 3x3 window has nine votes. Repeat border pixels within the selection.
    static void apply(int[] p,int w,int l,int t,int r,int b,int op){
        if(w<=0||p.length%w!=0||l<0||t<0||r>w||b>p.length/w||r<=l||b<=t||op<0||op>4)
            throw new IllegalArgumentException("Invalid selection");
        int[] before=op<3?p.clone():null;
        for(int y=t;y<b;y++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            for(int x=l;x<r;x++){
                int black=0;
                if(op<3)for(int dy=-1;dy<=1;dy++){
                    int row=Math.min(b-1,Math.max(t,y+dy))*w;
                    for(int dx=-1;dx<=1;dx++)
                        if(before[row+Math.min(r-1,Math.max(l,x+dx))]==0xff000000)black++;
                }
                boolean ink=op==4 || op==0&&black>=5 || op==1&&black>0 || op==2&&black==9;
                p[y*w+x]=ink?0xff000000:-1;
            }
        }
    }
}
