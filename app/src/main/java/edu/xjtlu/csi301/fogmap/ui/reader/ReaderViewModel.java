package edu.xjtlu.csi301.fogmap.ui.reader;

import android.app.Application;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.lifecycle.*;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import java.io.*;
import java.nio.file.Files;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class ReaderViewModel extends AndroidViewModel {
    public record Page(Bitmap bitmap,int number,int count,String error){}
    public final SavedStateHandle saved;
    public final MutableLiveData<Page> page=new MutableLiveData<>();
    private final ExecutorService executor=Executors.newSingleThreadExecutor();private final AtomicInteger request=new AtomicInteger();
    private PdfRenderer renderer;private ParcelFileDescriptor descriptor;private String material;private boolean opening;
    private final Handler main=new Handler(Looper.getMainLooper());
    public ReaderViewModel(@NonNull Application app,SavedStateHandle saved){super(app);this.saved=saved;}
    public void open(CourseData data,CourseData.Material m,int initial){
        if(opening||(material!=null&&material.equals(m.id)&&page.getValue()!=null&&page.getValue().error()==null))return;material=m.id;opening=true;
        Integer last=saved.get("page");int target=last==null?initial:last;
        executor.execute(()->{File file=null;try{
            closeRenderer();
            File dir=new File(getApplication().getCacheDir(),"pdf");if(!dir.exists()&&!dir.mkdirs())throw new IOException("Cannot prepare PDF cache");
            file=new File(dir,m.sha256+".pdf");
            if(!file.exists()){File temp=new File(dir,m.sha256+".part");try(InputStream in=getApplication().getAssets().open(data.assetBase+"/"+m.pdfPath);OutputStream out=new FileOutputStream(temp)){byte[] bytes=new byte[16384];int read;while((read=in.read(bytes))!=-1)out.write(bytes,0,read);}Files.move(temp.toPath(),file.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            descriptor=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);renderer=new PdfRenderer(descriptor);
            int number=Math.max(1,Math.min(target,renderer.getPageCount()));main.post(()->{opening=false;if(!executor.isShutdown())render(number);});
        }catch(Exception e){closeRenderer();if(file!=null&&file.exists())file.delete();main.post(()->{opening=false;if(!executor.isShutdown())page.setValue(new Page(null,target,0,e.getMessage()));});}});
    }
    public void render(int number){int version=request.incrementAndGet();saved.set("page",number);
        executor.execute(()->{if(renderer==null)return;try{
            if(number<1||number>renderer.getPageCount())return;
            Bitmap bitmap;
            // Conversion from one-based content pages occurs only at this rendering boundary.
            try(PdfRenderer.Page p=renderer.openPage(number-1)){
                float scale=Math.min(2.5f,1800f/Math.max(p.getWidth(),p.getHeight()));
                bitmap=Bitmap.createBitmap(Math.max(1,(int)(p.getWidth()*scale)),Math.max(1,(int)(p.getHeight()*scale)),Bitmap.Config.ARGB_8888);bitmap.eraseColor(Color.WHITE);p.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            }
            if(version==request.get())page.postValue(new Page(bitmap,number,renderer.getPageCount(),null));else bitmap.recycle();
        }catch(Exception e){page.postValue(new Page(null,number,0,e.getMessage()));}});
    }
    private void closeRenderer(){if(renderer!=null){renderer.close();renderer=null;}try{if(descriptor!=null)descriptor.close();}catch(IOException ignored){}finally{descriptor=null;}}
    @Override protected void onCleared(){request.incrementAndGet();executor.execute(this::closeRenderer);executor.shutdown();}
}
