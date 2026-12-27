package app.trail.explorer;

final class Vision {
    static boolean detailed(int[] frame){
        double sum=0,squares=0;
        for(int x:frame){sum+=x;squares+=x*x;}
        double mean=sum/frame.length;
        return squares/frame.length-mean*mean>=196;
    }
    static double error(int[] a,int[] b){
        int sum=0;
        for(int i=0;i<a.length;i++)sum+=Math.abs(a[i]-b[i]);
        return (double)sum/a.length;
    }
    static boolean match(int[] a,int[] b){return detailed(a)&&error(a,b)<=14;}
}
