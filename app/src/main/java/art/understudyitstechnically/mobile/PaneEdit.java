package art.understudyitstechnically.mobile;

import java.util.Arrays;
import java.util.Objects;

/** Finished artwork coordinates in ten-thousandths. Source zero means all panes. */
public final class PaneEdit {
    public enum Tool { BOX, LASSO, ISLAND }
    public final int left,top,right,bottom,source,target;
    public final Tool tool;
    private final int[] points;

    public PaneEdit(int x,int y,int endX,int endY,int source,int target){
        this(Tool.BOX,new int[]{Math.min(x,endX),Math.min(y,endY),Math.max(x,endX),Math.max(y,endY)},source,target);
    }
    public PaneEdit(Tool tool,int[] xy,int source,int target){
        if(tool==null||xy==null||xy.length>256||xy.length%2!=0||
           (tool==Tool.BOX&&xy.length!=4)||(tool==Tool.LASSO&&xy.length<6)||
           (tool==Tool.ISLAND&&xy.length!=2)||source<0||source>10||target<1||target>10||source==target)
            throw new IllegalArgumentException("Invalid pane move");
        this.tool=tool;this.source=source;this.target=target;
        points=xy.clone();
        int l=10000,t=10000,r=0,b=0;
        for(int i=0;i<points.length;i+=2){
            int x=points[i],y=points[i+1];
            l=Math.min(l,x);t=Math.min(t,y);r=Math.max(r,x);b=Math.max(b,y);
        }
        if(l<0||t<0||r>10000||b>10000||(tool!=Tool.ISLAND&&(l==r||t==b)))
            throw new IllegalArgumentException("Invalid selection");
        left=l;top=t;right=r;bottom=b;
    }
    public int[] points(){return points.clone();}
    @Override public boolean equals(Object obj){
        if(!(obj instanceof PaneEdit))return false;
        PaneEdit m=(PaneEdit)obj;
        return tool==m.tool&&source==m.source&&target==m.target&&Arrays.equals(points,m.points);
    }
    @Override public int hashCode(){return Objects.hash(tool,source,target,Arrays.hashCode(points));}
}
