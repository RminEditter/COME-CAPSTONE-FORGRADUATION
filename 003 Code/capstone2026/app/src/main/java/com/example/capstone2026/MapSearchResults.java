package com.example.capstone2026;
import java.util.*;

/** One complete result set shared by the list and marker renderer; never grid-truncated. */
final class MapSearchResults {
    static List<CafeMapItem> select(List<CafeMapItem> cafes, String district, List<Tag> tags, boolean all,
                                   double south, double west, double north, double east, double lat, double lng) {
        List<CafeMapItem> result = new ArrayList<>();
        for (CafeMapItem cafe : MapCafeFilter.select(cafes, district, tags, all)) {
            if (!Double.isFinite(cafe.latitude) || !Double.isFinite(cafe.longitude)
                    || Math.abs(cafe.latitude) > 90 || Math.abs(cafe.longitude) > 180) continue;
            boolean longitude = west <= east ? cafe.longitude >= west && cafe.longitude <= east
                    : cafe.longitude >= west || cafe.longitude <= east;
            if (cafe.latitude >= south && cafe.latitude <= north && longitude) result.add(cafe);
        }
        result.sort(Comparator.comparingDouble((CafeMapItem c) -> distance(lat,lng,c.latitude,c.longitude))
                .thenComparing(c -> c.id));
        return result;
    }
    static double distance(double lat, double lng, double otherLat, double otherLng) {
        double a = Math.pow(Math.sin(Math.toRadians(otherLat-lat)/2),2)
                + Math.cos(Math.toRadians(lat))*Math.cos(Math.toRadians(otherLat))
                * Math.pow(Math.sin(Math.toRadians(otherLng-lng)/2),2);
        return 6371000 * 2 * Math.asin(Math.sqrt(Math.min(1, a)));
    }
}
