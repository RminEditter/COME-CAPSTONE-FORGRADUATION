package com.example.capstone2026;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class MapSearchResultsTest {
    private CafeMapItem cafe(String id,double lat,double lng,Tag... tags) {
        return new CafeMapItem(id,id,"대전 유성구","",Arrays.asList(tags),lat,lng);
    }
    @Test public void includesEveryCafeAtSameCoordinatesAndBeyondOldCap() {
        List<CafeMapItem> all=new ArrayList<>();
        for(int i=0;i<650;i++) all.add(cafe(""+i,36.3,127.3,Tag.DESSERT));
        assertEquals(650,MapSearchResults.select(all,"전체",Collections.emptyList(),true,36,127,37,128,36.3,127.3).size());
    }
    @Test public void boundsTagsAndDistrictShareOneResultSet() {
        CafeMapItem one=cafe("a",36.3,127.3,Tag.DESSERT,Tag.WORK_FRIENDLY);
        CafeMapItem two=cafe("b",36.4,127.4,Tag.DESSERT);
        List<CafeMapItem> all=Arrays.asList(one,two,cafe("outside",38,127),cafe("bad",Double.NaN,127));
        List<Tag> tags=Arrays.asList(Tag.DESSERT,Tag.WORK_FRIENDLY);
        assertEquals(Arrays.asList(one),MapSearchResults.select(all,"유성구",tags,true,36,127,37,128,36.3,127.3));
        assertEquals(Arrays.asList(one,two),MapSearchResults.select(all,"전체",tags,false,36,127,37,128,36.3,127.3));
        assertTrue(MapSearchResults.select(all,"서구",tags,false,36,127,37,128,36.3,127.3).isEmpty());
    }
    @Test public void distanceOrderChangesWithOriginAndTiesAreStable() {
        CafeMapItem a=cafe("a",36.3,127.3),b=cafe("b",36.4,127.4);
        assertEquals(Arrays.asList(b,a),MapSearchResults.select(Arrays.asList(a,b),"전체",Collections.emptyList(),true,36,127,37,128,36.4,127.4));
        assertEquals(0,MapSearchResults.distance(36,127,36,127),0.001);
        assertTrue(MapSearchResults.distance(36,127,37,127)>110000);
    }
    @Test public void crossingDateLineAndBoundaryCoordinatesAreIncluded() {
        List<CafeMapItem> cafes=Arrays.asList(cafe("east",0,179),cafe("west",0,-179),cafe("outside",0,0));
        assertEquals(2,MapSearchResults.select(cafes,"전체",Collections.emptyList(),true,-1,179,1,-179,0,180).size());
    }
}
