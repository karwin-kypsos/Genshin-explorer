package app.trail.explorer;

/** Detect a circular crop near the upper left in a 320 x 180 guide frame. */
final class GuideMap {
    static final int[] dx=new int[48],dy=new int[48];
    static {
        for(int i=0;i<48;i++){
            dx[i]=(int)Math.round(Math.cos(i*Math.PI/24)*1024);
            dy[i]=(int)Math.round(Math.sin(i*Math.PI/24)*1024);
        }
    }
    static int sample(byte[] f,int x,int y,int r,int i){
        int u=x+((dx[i]*r+512)>>10),v=y+((dy[i]*r+512)>>10);
        return f[Math.max(0,v)*320+Math.max(0,u)]&255;
    }
    static int score(byte[] f,int x,int y,int r){
        int total=0,strong=0;
        for(int i=0;i<48;i++){
            int a=sample(f,x,y,r-2,i),b=sample(f,x,y,r+1,i);
            int delta=Math.abs(a-b)-Math.abs(a-sample(f,x,y,r-4,i))/2;
            if(delta>22)strong++;
            total+=Math.max(0,Math.min(70,delta));
        }
        return strong<25?0:total/48;
    }
    static MapMotion.Circle detect(byte[] f){
        int best=0,bx=0,by=0,br=0;
        for(int r=14;r<=44;r+=2)for(int y=r;y<=r+14;y+=2)for(int x=r;x<=r+30;x+=2){
            int s=score(f,x,y,r);
            if(s>best){best=s;bx=x;by=y;br=r;}
        }
        if(best<31)return null;
        for(int r=Math.max(12,br-2),limit=br+2;r<=limit;r++)
            for(int y=Math.max(r,by-2),end=by+2;y<=end;y++)
                for(int x=Math.max(r,bx-2),right=bx+2;x<=right;x++){
                    int s=score(f,x,y,r);
                    if(s>best){best=s;bx=x;by=y;br=r;}
                }
        return new MapMotion.Circle((bx+.5)/320,(by+.5)/180,Math.min(45,br)/180.);
    }
}
