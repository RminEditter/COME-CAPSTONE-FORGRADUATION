# 지도와 카페 목록 연동

- 최초 진입 및 지역/내 위치 이동 후 보이는 지도 영역을 검색합니다.
- 사용자가 지도를 이동/확대하면 기존 검색 목록을 유지합니다. '이 지역에서 검색'을 누르면 새 영역을 반영합니다.
- 상세 필터의 AND/OR와 자치구 조건은 지도와 목록에 동일하게 적용합니다.
- 목록은 검색 결과 전체를 거리순으로 표시하며, 마커 밀집도 처리로 목록을 자르지 않습니다.
- 현재 위치를 알면 내 위치 기준, 그렇지 않으면 검색 영역 중심 기준으로 거리를 계산합니다.
- 목록 선택: 마커 강조 및 지도 이동. 마커 선택: 목록 펼치기 및 해당 항목으로 스크롤.
- 선택 마커는 격자 생략 대상에서 제외하며, 근처 일반 마커가 덮지 않도록 합니다.
- 상세 보기 버튼은 기존 카페 상세 화면으로 연결됩니다.
- 카페/평가 데이터는 화면 진입 시 조회합니다. 지도 이동이나 지역 검색은 메모리 데이터로 처리하며 Firebase를 재조회하지 않습니다.
- 지도 복귀 시 평점을 다시 조회합니다. 평점 조회 실패는 카페 검색을 막지 않습니다.

## 검증
단위 테스트 MapSearchResultsTest: 650개 목록 보존, 영역/AND/OR/지역 필터, 거리순, 잘못된 좌표 및 경계 좌표.
온라인 지도 통합 테스트 MapResultsTest: 메모리에만 350개 테스트 카페 주입, 선택 마커와 목록 상태 유지, 시트 펼치기.
실제 Firebase 기록을 쓰지 않습니다. 일반 기기 테스트에서는 온라인 테스트를 건너뜁니다.

    gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.capstone2026.MapResultsTest -Pandroid.testInstrumentationRunnerArguments.onlineMapTest=true

PowerShell에서는 각 -P 인자를 따옴표로 감싸세요. Android 에뮬레이터와 지도 타일 네트워크 연결이 필요합니다.
