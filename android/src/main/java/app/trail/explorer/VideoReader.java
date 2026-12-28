package app.trail.explorer;

import android.content.Context;
import android.graphics.Rect;
import android.media.*;
import android.net.Uri;
import android.os.SystemClock;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Seek once to a sync sample, then decode all dependent video frames in order. */
final class VideoReader {
    static void read(Context context,File file,Uri uri,int start,int end,MapMotion.Circle guide,
                     MapWindow window,BooleanSupplier stop,IntConsumer progress)throws Exception{
        MediaExtractor source=new MediaExtractor();
        try{
            if(file!=null)source.setDataSource(file.getAbsolutePath());
            else source.setDataSource(context,uri,null);
            for(int i=0;i<source.getTrackCount();i++){
                MediaFormat format=source.getTrackFormat(i);
                String mime=format.getString(MediaFormat.KEY_MIME);
                if(mime==null||!mime.startsWith("video/"))continue;
                source.selectTrack(i);
                format.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
                int initial=window.maps.size();
                Exception failure=null;
                for(boolean software:new boolean[]{true,false}){
                    if(stop.getAsBoolean())throw new InterruptedException();
                    try{
                        source.seekTo(start*1000L,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                        MediaCodec codec=decoder(mime,software);
                        try{
                            codec.configure(format,null,null,0);
                            codec.start();
                            decode(source,codec,start,end,guide,window,stop,progress);
                            return;
                        }finally{codec.release();}
                    }catch(InterruptedException e){throw e;}
                    catch(Exception e){
                        failure=e;
                        window.maps.subList(initial,window.maps.size()).clear();
                        window.scenes.subList(initial,window.scenes.size()).clear();
                    }
                }
                throw new IOException("Decoder could not deliver timed frames",failure);
            }
            throw new IOException("Missing video track");
        }finally{source.release();}
    }
    private static MediaCodec decoder(String mime,boolean software)throws IOException{
        if(software){
            for(MediaCodecInfo info:new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()){
                if(info.isEncoder()||!info.isSoftwareOnly())continue;
                for(String type:info.getSupportedTypes())
                    if(mime.equalsIgnoreCase(type))return MediaCodec.createByCodecName(info.getName());
            }
            throw new IOException("Software decoder unavailable");
        }
        return MediaCodec.createDecoderByType(mime);
    }
    private static void decode(MediaExtractor source,MediaCodec codec,int start,int end,
                               MapMotion.Circle guide,MapWindow window,BooleanSupplier stop,
                               IntConsumer progress)throws Exception{
        MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
        VideoSamples.Clock clock=new VideoSamples.Clock(start);
        boolean eof=false;
        long last=SystemClock.elapsedRealtime();
        while(clock.nextUs<=end*1000L){
            if(stop.getAsBoolean())throw new InterruptedException();
            if(SystemClock.elapsedRealtime()-last>15000)throw new IOException("Stalled video decoder");
            if(!eof){
                int slot=codec.dequeueInputBuffer(2000);
                if(slot>=0){
                    ByteBuffer input=codec.getInputBuffer(slot);
                    input.clear();
                    int size=source.readSampleData(input,0);
                    if(size<0){
                        eof=true;
                        codec.queueInputBuffer(slot,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                    }else{
                        codec.queueInputBuffer(slot,0,size,source.getSampleTime(),0);
                        source.advance();
                    }
                }
            }
            int output=codec.dequeueOutputBuffer(info,2000);
            if(output<0)continue;
            try{
                int t=(int)(clock.nextUs/1000);
                if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0&&clock.accept(info.presentationTimeUs)){
                    try(Image image=codec.getOutputImage(output)){
                        if(image==null)throw new IOException("No YUV output");
                        Image.Plane y=image.getPlanes()[0];
                        Rect crop=image.getCropRect();
                        boolean full=codec.getOutputFormat(output).getInteger(MediaFormat.KEY_COLOR_RANGE,0)==MediaFormat.COLOR_RANGE_FULL;
                        VideoSamples.Plane plane=new VideoSamples.Plane(y.getBuffer(),y.getRowStride(),y.getPixelStride(),
                            crop.left,crop.top,crop.width(),crop.height(),full);
                        window.add(guide.sampleGuide((double)crop.width()/crop.height(),plane),plane.grid());
                    }
                    last=SystemClock.elapsedRealtime();
                    if((t-start)%1000==0)progress.accept(t);
                }
                if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0&&clock.nextUs<=end*1000L)
                    throw new IOException("Premature video end");
            }finally{codec.releaseOutputBuffer(output,false);}
        }
    }
}
