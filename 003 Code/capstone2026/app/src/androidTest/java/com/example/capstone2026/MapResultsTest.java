package com.example.capstone2026;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.recyclerview.widget.RecyclerView;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import java.io.*;
import java.lang.reflect.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class MapResultsTest {
    private Object get(Object object,String field) {
        try { Field f=object.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(object); }
        catch(Exception e){throw new AssertionError(e);}
    }
    private void call(Object object,String method,Class<?>[] types,Object... args) {
        try { Method m=object.getClass().getDeclaredMethod(method,types);m.setAccessible(true);m.invoke(object,args); }
        catch(Exception e){throw new AssertionError(e);}
    }
    @Test public void listIncludesHiddenMarkersAndSelectionSurvivesCameraMove() throws Exception {
        org.junit.Assume.assumeTrue("Requires online map tiles", "true".equals(
                InstrumentationRegistry.getArguments().getString("onlineMapTest")));
        android.app.UiAutomation automation = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        automation.grantRuntimePermission("com.example.capstone2026",android.Manifest.permission.ACCESS_COARSE_LOCATION);
        automation.grantRuntimePermission("com.example.capstone2026",android.Manifest.permission.ACCESS_FINE_LOCATION);
        try(ActivityScenario<MapActivity> scenario=ActivityScenario.launch(MapActivity.class)) {
            boolean[] ready={false};
            for(int i=0;i<100 && !ready[0];i++) {
                scenario.onActivity(a->ready[0]=(boolean)get(a,"styleReady") && a.findViewById(R.id.btnSearchMapArea).isEnabled());
                if(!ready[0]) SystemClock.sleep(300);
            }
            assertTrue("Map style and catalog must load for integration test",ready[0]);
            CafeMapItem[] target={null};
            scenario.onActivity(a->{
                try { Field f=a.getClass().getDeclaredField("dataLoaded");f.setAccessible(true);f.set(a,true); }
                catch(Exception e){throw new AssertionError(e);}
                call(a,"searchThisArea",new Class<?>[0]);
                double[] bounds=(double[])get(a,"searchBounds");
                List<CafeMapItem> items=(List<CafeMapItem>)get(a,"allCafeItems");items.clear();
                for(int i=0;i<350;i++) items.add(new CafeMapItem("fixture-"+i,"테스트 카페 "+i,"대전 유성구","#카공 #디저트",
                        Arrays.asList(Tag.WORK_FRIENDLY,Tag.DESSERT),(bounds[0]+bounds[2])/2,(bounds[1]+bounds[3])/2));
                call(a,"showFilteredCafeMarkers",new Class<?>[0]);
                RecyclerView list=a.findViewById(R.id.mapCafeList);
                assertEquals(350,list.getAdapter().getItemCount());
                assertTrue(((TextView)a.findViewById(R.id.mapResultCount)).getText().toString().contains("350"));
                target[0]=items.get(349);
                call(a,"selectCafe",new Class<?>[]{CafeMapItem.class,boolean.class},target[0],true);
                assertSame(target[0],get(a,"selectedCafeItem"));
                assertNotNull(get(a,"selectedMarker"));
            });
            SystemClock.sleep(1800);
            scenario.onActivity(a->{
                assertSame(target[0],get(a,"selectedCafeItem"));
                assertEquals(350,((RecyclerView)a.findViewById(R.id.mapCafeList)).getAdapter().getItemCount());
                call(a,"selectCafe",new Class<?>[]{CafeMapItem.class,boolean.class},target[0],false);
            });
            SystemClock.sleep(600);
            scenario.onActivity(a->{
                BottomSheetBehavior<View> behavior=(BottomSheetBehavior<View>)get(a,"bottomSheetBehavior");
                assertEquals(BottomSheetBehavior.STATE_EXPANDED,behavior.getState());
            });
            Bitmap screen=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
            File file=new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getExternalFilesDir(null),"map-results-test.png");
            try(FileOutputStream out=new FileOutputStream(file)){screen.compress(Bitmap.CompressFormat.PNG,100,out);}finally{screen.recycle();}
            try(android.os.ParcelFileDescriptor result=InstrumentationRegistry.getInstrumentation().getUiAutomation()
                    .executeShellCommand("cp " + file.getAbsolutePath() + " /sdcard/Download/cafefit-map-results-test.png");
                FileInputStream stream=new FileInputStream(result.getFileDescriptor())) {
                byte[] buffer=new byte[1024]; while(stream.read(buffer)!=-1) { }
            }
        }
    }
}
