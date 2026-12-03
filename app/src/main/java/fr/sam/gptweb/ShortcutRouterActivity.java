package fr.sam.gptweb;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.os.Bundle;
import android.content.ComponentName;

public final class ShortcutRouterActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Intent incoming=getIntent();
        if(!ConversationShortcuts.ACTION_OPEN.equals(incoming.getAction())){
            finish();
            return;
        }
        String conversation=ConversationShortcuts.canonicalUrl(incoming.getDataString());
        if(conversation==null){
            finish();
            return;
        }

        ActivityManager manager=(ActivityManager)getSystemService(ACTIVITY_SERVICE);
        if(manager!=null){
            for(ActivityManager.AppTask task:manager.getAppTasks()){
                ActivityManager.RecentTaskInfo info=task.getTaskInfo();
                if(info==null || info.baseIntent==null) continue;
                Intent base=info.baseIntent;
                ComponentName component=base.getComponent();
                if(component==null || !MainActivity.class.getName().equals(component.getClassName())) continue;
                String taskUrl=ConversationShortcuts.canonicalUrl(base.getDataString());
                if(conversation.equals(taskUrl)){
                    try{
                        task.moveToFront();
                        finish();
                        return;
                    } catch(Exception ignored) {
                        // Task was removed after inspection. Open a new one instead.
                    }
                }
            }
        }

        Intent open=new Intent(this,MainActivity.class);
        open.setAction(Intent.ACTION_VIEW);
        open.setData(android.net.Uri.parse(conversation));
        open.putExtra(ConversationShortcuts.EXTRA_TITLE,incoming.getStringExtra(ConversationShortcuts.EXTRA_TITLE));
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT
            | Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            | Intent.FLAG_ACTIVITY_RETAIN_IN_RECENTS);
        startActivity(open);
        finish();
    }
}
