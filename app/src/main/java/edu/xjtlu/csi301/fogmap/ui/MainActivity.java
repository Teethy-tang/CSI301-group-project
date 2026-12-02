package edu.xjtlu.csi301.fogmap.ui;

import android.animation.ValueAnimator;
import android.os.Bundle;
import android.content.Intent;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.*;
import androidx.navigation.*;
import androidx.navigation.fragment.NavHostFragment;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.databinding.ActivityMainBinding;

public final class MainActivity extends AppCompatActivity {
    private NavController nav;
    private int campusBackdropImage;
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        WindowCompat.setDecorFitsSystemWindows(getWindow(),false);
        ActivityMainBinding b=ActivityMainBinding.inflate(getLayoutInflater());setContentView(b.getRoot());
        WindowCompat.getInsetsController(getWindow(),b.root).setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(b.root,(view,insets)->{
            Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());
            Insets ime=insets.getInsets(WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom));return WindowInsetsCompat.CONSUMED;
        });
        NavHostFragment host=(NavHostFragment)getSupportFragmentManager().findFragmentById(R.id.nav_host);
        nav=host.getNavController();
        b.bottomNav.setLabelMaxLines(2);
        b.toolbar.setOnMenuItemClickListener(item->{
            if(item.getItemId()!=R.id.account_avatar)return false;
            NavDestination current=nav.getCurrentDestination();
            if(current!=null&&current.getId()!=R.id.settings)navigate(R.id.settings,null);
            return true;
        });
        b.toolbar.setNavigationOnClickListener(v->getOnBackPressedDispatcher().onBackPressed());
        b.bottomNav.setOnItemSelectedListener(item->{
            if(nav.getCurrentDestination()!=null&&nav.getCurrentDestination().getId()==item.getItemId())return true;
            navigate(item.getItemId(),null);return false;
        });
        nav.addOnDestinationChangedListener((controller,destination,args)->{
            boolean home=destination.getId()==R.id.courses;
            boolean fullscreenGraph = destination.getId() == R.id.fullscreen_graph_page;
            applyCampusBackdrop(b, destination.getId());
            b.toolbar.setTitle(destination.getLabel());
            if(home)b.toolbar.setNavigationIcon((android.graphics.drawable.Drawable)null);else b.toolbar.setNavigationIcon(R.drawable.ic_back);
            b.toolbar.setNavigationContentDescription(home ? 0 : R.string.back);
            b.bottomNav.setVisibility(destination.getId()==R.id.reader||fullscreenGraph?View.GONE:View.VISIBLE);
            int selected=destination.getId();if(selected==R.id.study||selected==R.id.reader||selected==R.id.review)selected=R.id.courses;
            if(b.bottomNav.getMenu().findItem(selected)!=null)b.bottomNav.getMenu().findItem(selected).setChecked(true);
        });
        var app=(edu.xjtlu.csi301.fogmap.FogMapApp)getApplication();app.courses().state().observe(this,s->{if(!s.loading())app.alarms().reconcile();});app.session().state().observe(this,t->{app.alarms().reconcile();refreshProfileAvatar();});
        if(saved==null)openReminder(getIntent());
    }
    private void applyCampusBackdrop(ActivityMainBinding binding, int destination) {
        if (destination == R.id.courses) {
            binding.campusBackground.setVisibility(View.GONE);
            return;
        }

        boolean graph = destination == R.id.fullscreen_graph_page;
        int image = graph ? R.drawable.xjtlu_central_building : R.drawable.xjtlu_campus_panorama;
        if (image != campusBackdropImage) {
            binding.campusBackground.setImageResource(image);
            campusBackdropImage = image;
        }
        float opacity = graph || destination == R.id.reader || destination == R.id.schedule ? 0.10f : 0.16f;
        binding.campusBackground.setAlpha(opacity);
        binding.campusBackground.setVisibility(View.VISIBLE);
    }

    public void showProfileAvatar(String avatar){
        com.google.android.material.appbar.MaterialToolbar toolbar=findViewById(R.id.toolbar);var item=toolbar.getMenu().findItem(R.id.account_avatar);if(item==null)return;
        int size=Math.round(40*getResources().getDisplayMetrics().density);android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(size,size,android.graphics.Bitmap.Config.ARGB_8888);android.graphics.Canvas canvas=new android.graphics.Canvas(bitmap);android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);paint.setColor(0xffe3eaf9);canvas.drawCircle(size/2f,size/2f,size/2f,paint);paint.setTextSize(size*.64f);paint.setTextAlign(android.graphics.Paint.Align.CENTER);canvas.drawText(edu.xjtlu.csi301.fogmap.logic.ProfileRules.symbol(avatar),size/2f,size/2f-(paint.ascent()+paint.descent())/2f,paint);item.setIcon(new android.graphics.drawable.BitmapDrawable(getResources(),bitmap));
    }
    private void refreshProfileAvatar(){
        var app=(edu.xjtlu.csi301.fogmap.FogMapApp)getApplication();var token=app.session().token();
        com.google.android.material.appbar.MaterialToolbar toolbar=findViewById(R.id.toolbar);var item=toolbar.getMenu().findItem(R.id.account_avatar);if(item!=null)item.setIcon(R.drawable.ic_account_avatar);
        if(token.uid()==null)return;
        edu.xjtlu.csi301.fogmap.data.remote.PublicProfiles.load(app.community(),app.session(),token,token.uid(),profile->{if(profile!=null&&!isDestroyed()){app.session().publicName(token,profile.name());showProfileAvatar(profile.avatar());}},e->{});
    }
    public void setFullscreenGraphTitle(CharSequence title) {
        NavDestination current = nav.getCurrentDestination();
        if (current != null && current.getId() == R.id.fullscreen_graph_page) {
            com.google.android.material.appbar.MaterialToolbar toolbar = findViewById(R.id.toolbar);
            toolbar.setTitle(title);
        }
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);openReminder(intent);}
    private void openReminder(Intent intent){if(intent==null||!intent.hasExtra("eventId"))return;var app=(edu.xjtlu.csi301.fogmap.FogMapApp)getApplication();var token=app.session().token();String hash=intent.getStringExtra("accountHash");if(token.uid()!=null&&edu.xjtlu.csi301.fogmap.data.local.LocalRepository.accountDigest(token.uid()).equals(hash)){Bundle args=new Bundle();args.putString("eventId",intent.getStringExtra("eventId"));navigate(R.id.schedule,args);}intent.removeExtra("eventId");}
    @Override protected void onResume(){super.onResume();var app=(edu.xjtlu.csi301.fogmap.FogMapApp)getApplication();app.alarms().reconcile();}
    public void navigate(int destination,Bundle args){
        NavHostFragment host=(NavHostFragment)getSupportFragmentManager().findFragmentById(R.id.nav_host);
        androidx.fragment.app.Fragment current=host.getChildFragmentManager().getPrimaryNavigationFragment();
        Runnable action=()->{
            NavOptions.Builder options=new NavOptions.Builder();
            if(ValueAnimator.areAnimatorsEnabled()){
                options.setEnterAnim(R.anim.page_enter).setExitAnim(R.anim.page_exit)
                        .setPopEnterAnim(R.anim.page_enter).setPopExitAnim(R.anim.page_exit);
            }
            nav.navigate(destination,args,options.build());
        };
        if(current instanceof edu.xjtlu.csi301.fogmap.ui.personal.PersonalFragment editor)editor.leave(action);else action.run();
    }
}
