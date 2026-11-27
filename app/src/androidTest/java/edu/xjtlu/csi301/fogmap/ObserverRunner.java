package edu.xjtlu.csi301.fogmap;
import android.app.UiAutomation;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

import java.io.*;

/** Runs against the test APK itself so the target app's boot alarm remains alive. */

public final class ObserverRunner extends android.app.Instrumentation {
    private void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    @Override public void onCreate(android.os.Bundle args){super.onCreate(args);start();}
    @Override public void onStart(){android.os.Bundle result=new android.os.Bundle();try{observe();result.putString("stream","OK (1 test)\n");finish(-1,result);}catch(Throwable e){result.putString("stream",android.util.Log.getStackTraceString(e));finish(0,result);}}
    private AccessibilityNodeInfo find(AccessibilityNodeInfo node,String text){if(node==null)return null;if(node.getText()!=null&&node.getText().toString().equals(text))return node;for(int i=0;i<node.getChildCount();i++){var found=find(node.getChild(i),text);if(found!=null)return found;}return null;}
    private void shell(UiAutomation ui,String command)throws Exception{try(var fd=ui.executeShellCommand(command);var in=new FileInputStream(fd.getFileDescriptor())){while(in.read()!=-1){}}}
    private void observe()throws Exception{
        var inst=this;var ui=inst.getUiAutomation();shell(ui,"input keyevent KEYCODE_WAKEUP");shell(ui,"wm dismiss-keyguard");shell(ui,"cmd statusbar expand-notifications");
        long end=SystemClock.elapsedRealtime()+150000;AccessibilityNodeInfo title=null;
        while(SystemClock.elapsedRealtime()<end){title=find(ui.getRootInActiveWindow(),"Verification reboot reminder");if(title!=null)break;SystemClock.sleep(150);}
        check(title!=null,"No reboot-scheduled notification appeared");AccessibilityNodeInfo clickable=title;while(clickable!=null&&!clickable.isClickable())clickable=clickable.getParent();check(clickable!=null,"Notification is not clickable");check(clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK),"Click failed");
        end=SystemClock.elapsedRealtime()+15000;boolean opened=false;while(SystemClock.elapsedRealtime()<end){AccessibilityNodeInfo root=ui.getRootInActiveWindow();if(root!=null&&"edu.xjtlu.csi301.fogmap".contentEquals(root.getPackageName())&&find(root,"Verification reboot reminder")!=null){opened=true;break;}SystemClock.sleep(100);}check(opened,"Notification did not open the matching event");
        File dir=new File(inst.getTargetContext().getExternalFilesDir(null),"verification");dir.mkdirs();try(var out=new FileOutputStream(new File(dir,"notification-open-event-api"+android.os.Build.VERSION.SDK_INT+".png"))){ui.takeScreenshot().compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}
    }
}
