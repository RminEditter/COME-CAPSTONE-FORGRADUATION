package com.example.capstone2026;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.GridLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class SurveyActivity extends AppCompatActivity {
    public static final String EXTRA_REQUIRED = "required_survey";
    private boolean requiredSurvey;
    private boolean savingSurvey;

    private ViewPager2 viewPagerSurvey;
    private TextView txtProgress;
    private ProgressBar progressSurvey;
    private Button btnPrev, btnNext;
    private TextView btnCloseSurvey;

    private ArrayList<Question> questions;
    private ArrayList<String> selectedTags = new ArrayList<>();
    private String priorityTag = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_survey);

        viewPagerSurvey = findViewById(R.id.viewPagerSurvey);
        txtProgress = findViewById(R.id.txtProgress);
        progressSurvey = findViewById(R.id.progressSurvey);
        btnPrev = findViewById(R.id.btnPrev);
        btnNext = findViewById(R.id.btnNext);
        btnCloseSurvey = findViewById(R.id.btnCloseSurvey);

        requiredSurvey = getIntent().getBooleanExtra(EXTRA_REQUIRED, false);
        if (requiredSurvey) {
            btnCloseSurvey.setText("로그아웃");
            getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
                @Override public void handleOnBackPressed() {
                    if (savingSurvey) return;
                    int current = viewPagerSurvey.getCurrentItem();
                    if (current > 0) viewPagerSurvey.setCurrentItem(current - 1, true);
                    else confirmRequiredSurveyExit();
                }
            });
        }
        setupQuestions();

        SurveyPagerAdapter adapter = new SurveyPagerAdapter(questions);
        viewPagerSurvey.setAdapter(adapter);
        viewPagerSurvey.setUserInputEnabled(false);

        updateProgress(0);

        btnCloseSurvey.setOnClickListener(v -> {
            if (requiredSurvey) { confirmRequiredSurveyExit(); return; }
            Intent intent = new Intent(SurveyActivity.this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            finish();
        });

        btnPrev.setOnClickListener(v -> {
            int current = viewPagerSurvey.getCurrentItem();
            if (current > 0) {
                viewPagerSurvey.setCurrentItem(current - 1, true);
            }
        });

        btnNext.setOnClickListener(v -> {
            int current = viewPagerSurvey.getCurrentItem();

            if (!questions.get(current).isAnswered()) {
                Toast.makeText(this, "항목을 선택해주세요.", Toast.LENGTH_SHORT).show();
                return;
            }

            if (current < questions.size() - 1) {
                viewPagerSurvey.setCurrentItem(current + 1, true);
            } else {
                submitSurvey();
            }
        });

        viewPagerSurvey.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateProgress(position);
            }
        });
    }

    private void confirmRequiredSurveyExit() {
        if (savingSurvey) return;
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("취향 설문을 완료해 주세요")
                .setMessage("맞춤 추천을 시작하려면 설문이 필요해요. 지금 나가면 로그아웃되며 다음 로그인 때 다시 진행할 수 있어요.")
                .setNegativeButton("계속 작성", null)
                .setPositiveButton("로그아웃", (dialog, which) -> {
                    FirebaseAuth.getInstance().signOut();
                    startActivity(new Intent(this, LoginActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    finish();
                }).show();
    }

    private void setupQuestions() {
        questions = new ArrayList<>();

        questions.add(new Question(
                "어떤 분위기의 카페를 찾고 있나요?",
                "최대 2개까지 선택할 수 있어요.",
                true,
                2,
                new Option("조용하고 차분한 분위기", "WORK_FRIENDLY"),
                new Option("카공하기 좋은 곳", "WORK_FRIENDLY"),
                new Option("인테리어가 예쁜 곳", "INTERIOR_PRETTY"),
                new Option("커피가 맛있는 곳", "DRINK_TASTY"),
                new Option("디저트가 맛있는 곳", "DESSERT"),
                new Option("힙한 감성의 카페", "HIP"),
                new Option("대화하기 좋은 곳", "INTERIOR_PRETTY")
        ));

        questions.add(new Question(
                "누구와 방문하시나요?",
                "",
                false,
                new Option("혼자", "SOLO"),
                new Option("친구", "FRIEND"),
                new Option("연인", "COUPLE"),
                new Option("가족", "FAMILY"),
                new Option("직장동료", "COLLEAGUE")
        ));

        questions.add(new Question(
                "어떤 커피를 선호하시나요?",
                "",
                false,
                new Option("고소한 원두", "BEAN_NUTTY"),
                new Option("산미 있는 원두", "BEAN_ACIDIC"),
                new Option("둘 다 괜찮음", "BEAN_NUTTY,BEAN_ACIDIC"),
                new Option("커피는 중요하지 않음", "")
        ));

        questions.add(new Question(
                "음료는 무엇을 더 자주 드시나요?",
                "",
                false,
                new Option("커피", "DRINK_TASTY"),
                new Option("논커피", "DRINK_TASTY"),
                new Option("둘 다", "DRINK_TASTY")
        ));

        questions.add(new Question(
                "디저트를 드실 예정인가요?",
                "",
                false,
                new Option("꼭 먹는다", "DESSERT"),
                new Option("있으면 먹는다", "DESSERT"),
                new Option("관심 없다", "")
        ));

        questions.add(new Question(
                "카페 규모는?",
                "",
                false,
                new Option("아담한 개인카페", "SMALL_CAFE"),
                new Option("적당한 규모", ""),
                new Option("넓은 대형카페", "LARGE_CAFE")
        ));

        // =========================
        // 카공 세부 조건
        // =========================
        questions.add(new Question(
                "카페에서 작업하거나 노트북을 사용하시나요?",
                "원하는 조건을 모두 선택할 수 있어요.",
                true,
                3,
                new Option("콘센트가 많은 곳", "OUTLET_MANY"),
                new Option("와이파이가 빠른 곳", "WIFI_FAST"),
                new Option("노트북 사용이 편한 곳", "LAPTOP_OK")
        ));

        questions.add(new Question(
                "지금 가장 중요한 것은?",
                "추천 점수의 가중치로 사용돼요.",
                false,
                new Option("분위기", "MOOD"),
                new Option("커피 맛", "DRINK_TASTY"),
                new Option("디저트", "DESSERT"),
                new Option("작업하기 편함", "WORK_FRIENDLY"),
                new Option("접근성(거리)", "DISTANCE"),
                new Option("사진 찍기 좋음", "INTERIOR_PRETTY")
        ));

        questions.add(new Question(
                "스페셜티 커피에 관심이 있나요?",
                "",
                false,
                new Option("매우 좋아함", "SPECIALTY_DRIP"),
                new Option("가끔 마심", "SPECIALTY_DRIP"),
                new Option("관심 없음", "")
        ));
    }

    private void updateProgress(int position) {
        txtProgress.setText((position + 1) + " / " + questions.size());
        progressSurvey.setMax(questions.size());
        progressSurvey.setProgress(position + 1);
        btnPrev.setVisibility(position == 0 ? View.INVISIBLE : View.VISIBLE);
        btnNext.setText(position == questions.size() - 1 ? "추천 카페 보기" : "다음");
    }

    private void submitSurvey() {
        selectedTags.clear();

        for (int i = 0; i < questions.size(); i++) {
            Question question = questions.get(i);

            if (i == 7) { // 8번째 질문: 가장 중요한 가중치 태그
                priorityTag = question.getSelectedTag();
            } else {
                selectedTags.addAll(question.getSelectedTags());
            }
        }

        saveSurveyToFirestore(selectedTags, priorityTag);
    }

    static class Option {
        String text;
        String tag;

        Option(String text, String tag) {
            this.text = text;
            this.tag = tag;
        }
    }

    static class Question {
        String title;
        String subtitle;
        boolean multiple;
        int maxSelections;
        ArrayList<Option> options = new ArrayList<>();
        ArrayList<Integer> selectedIndexes = new ArrayList<>();

        Question(String title, String subtitle, boolean multiple, Option... options) {
            this.title = title;
            this.subtitle = subtitle;
            this.multiple = multiple;

            // 기본 다중 선택 개수는 2개
            this.maxSelections = 2;

            for (Option option : options) {
                this.options.add(option);
            }
        }

        Question(String title, String subtitle, boolean multiple, int maxSelections, Option... options) {
            this.title = title;
            this.subtitle = subtitle;
            this.multiple = multiple;

            // 질문별 최대 선택 개수를 지정
            this.maxSelections = maxSelections;

            for (Option option : options) {
                this.options.add(option);
            }
        }

        boolean isAnswered() {
            return !selectedIndexes.isEmpty();
        }

        ArrayList<String> getSelectedTags() {
            ArrayList<String> result = new ArrayList<>();

            for (int index : selectedIndexes) {
                String tag = options.get(index).tag;

                if (tag == null || tag.isEmpty()) {
                    continue;
                }

                String[] splitTags = tag.split(",");
                for (String t : splitTags) {
                    String cleanTag = t.trim();
                    if (!cleanTag.isEmpty() && !result.contains(cleanTag)) {
                        result.add(cleanTag);
                    }
                }
            }

            return result;
        }

        String getSelectedTag() {
            ArrayList<String> tags = getSelectedTags();
            if (tags.isEmpty()) return "";
            return tags.get(0);
        }
    }

    class SurveyPagerAdapter extends RecyclerView.Adapter<SurveyPagerAdapter.SurveyViewHolder> {

        private ArrayList<Question> questionList;

        SurveyPagerAdapter(ArrayList<Question> questionList) {
            this.questionList = questionList;
        }

        @NonNull
        @Override
        public SurveyViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_survey_page, parent, false);
            return new SurveyViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull SurveyViewHolder holder, int position) {
            Question question = questionList.get(position);

            holder.txtQuestion.setText(question.title);
            holder.txtSubQuestion.setText(question.subtitle);
            holder.txtSubQuestion.setVisibility(question.subtitle.isEmpty() ? View.GONE : View.VISIBLE);

            holder.layoutOptions.removeAllViews();

            GridLayout grid = new GridLayout(SurveyActivity.this);
            grid.setColumnCount(3);
            grid.setUseDefaultMargins(false);
            holder.layoutOptions.addView(grid);

            // 폭이 좁은 휴대폰에서도 3열이 들어가도록 실제 컨테이너 폭을 기준으로 계산
            holder.layoutOptions.post(() -> {
                if (holder.getBindingAdapterPosition() == RecyclerView.NO_POSITION) return;
                grid.removeAllViews();
                int available = holder.layoutOptions.getWidth();
                if (available <= 0) return;
                int gap = dp(8);
                int cardWidth = (available - gap * 2) / 3;

                for (int i = 0; i < question.options.size(); i++) {
                    final int index = i;
                    Option option = question.options.get(i);
                    boolean selected = question.selectedIndexes.contains(i);

                    LinearLayout card = new LinearLayout(SurveyActivity.this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setGravity(Gravity.CENTER);
                    card.setPadding(dp(5), dp(10), dp(5), dp(10));
                    card.setMinimumHeight(dp(102));
                    card.setBackground(cardBackground(selected));
                    card.setClickable(true);
                    card.setFocusable(true);
                    card.setContentDescription(option.text + (selected ? ", 선택됨" : ", 선택 안 됨"));

                    TextView emoji = new TextView(SurveyActivity.this);
                    emoji.setText(optionIcon(option.text));
                    emoji.setTextSize(TypedValue.COMPLEX_UNIT_SP, 25);
                    emoji.setGravity(Gravity.CENTER);
                    card.addView(emoji);

                    TextView label = new TextView(SurveyActivity.this);
                    label.setText(option.text);
                    label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    label.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
                    label.setTextColor(Color.parseColor(selected ? "#805339" : "#463A32"));
                    label.setGravity(Gravity.CENTER);
                    label.setMaxLines(3);
                    LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    labelParams.topMargin = dp(8);
                    card.addView(label, labelParams);

                    GridLayout.LayoutParams params = new GridLayout.LayoutParams();
                    params.width = cardWidth;
                    params.height = dp(108);
                    params.rightMargin = (i % 3 == 2) ? 0 : gap;
                    params.bottomMargin = gap;
                    grid.addView(card, params);

                    card.setOnClickListener(v -> {
                        if (question.multiple) {
                            if (question.selectedIndexes.contains(index)) {
                                question.selectedIndexes.remove(Integer.valueOf(index));
                            } else if (question.selectedIndexes.size() >= question.maxSelections) {
                                Toast.makeText(SurveyActivity.this,
                                        "최대 " + question.maxSelections + "개까지만 선택할 수 있어요.",
                                        Toast.LENGTH_SHORT).show();
                                return;
                            } else {
                                question.selectedIndexes.add(index);
                            }
                        } else {
                            question.selectedIndexes.clear();
                            question.selectedIndexes.add(index);
                        }
                        // 화면의 선택 상태를 즉시 다시 그림
                        for (int j = 0; j < grid.getChildCount(); j++) {
                            LinearLayout child = (LinearLayout) grid.getChildAt(j);
                            boolean active = question.selectedIndexes.contains(j);
                            child.setBackground(cardBackground(active));
                            child.setContentDescription(question.options.get(j).text
                                    + (active ? ", 선택됨" : ", 선택 안 됨"));
                            TextView childLabel = (TextView) child.getChildAt(1);
                            childLabel.setTextColor(Color.parseColor(active ? "#805339" : "#463A32"));
                            childLabel.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
                        }
                    });
                }
            });
        }

        @Override
        public int getItemCount() {
            return questionList.size();
        }

        class SurveyViewHolder extends RecyclerView.ViewHolder {
            TextView txtQuestion, txtSubQuestion;
            LinearLayout layoutOptions;

            SurveyViewHolder(@NonNull View itemView) {
                super(itemView);
                txtQuestion = itemView.findViewById(R.id.txtQuestion);
                txtSubQuestion = itemView.findViewById(R.id.txtSubQuestion);
                layoutOptions = itemView.findViewById(R.id.layoutOptions);
            }
        }
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable cardBackground(boolean selected) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.parseColor(selected ? "#F5E5D8" : "#FFFFFF"));
        shape.setCornerRadius(dp(14));
        shape.setStroke(dp(selected ? 2 : 1),
                Color.parseColor(selected ? "#A16B4B" : "#E8DDD4"));
        return shape;
    }

    private String optionIcon(String label) {
        if (label.contains("조용") || label.contains("차분")) return "🌿";
        if (label.contains("카공") || label.contains("노트북") || label.contains("작업")) return "💻";
        if (label.contains("인테리어") || label.contains("사진")) return "✨";
        if (label.contains("디저트")) return "🍰";
        if (label.contains("힙")) return "🎧";
        if (label.contains("대화") || label.contains("친구")) return "💬";
        if (label.contains("혼자")) return "🧍";
        if (label.contains("연인")) return "💕";
        if (label.contains("가족")) return "👨‍👩‍👧";
        if (label.contains("직장")) return "💼";
        if (label.contains("고소")) return "🫘";
        if (label.contains("산미")) return "🍋";
        if (label.contains("둘 다")) return "☕";
        if (label.contains("커피") || label.contains("원두")) return "☕";
        if (label.contains("논커피") || label.contains("음료")) return "🥤";
        if (label.contains("먹")) return "🧁";
        if (label.contains("아담") || label.contains("개인카페")) return "🏠";
        if (label.contains("대형") || label.contains("넓은")) return "🏢";
        if (label.contains("규모")) return "🏡";
        if (label.contains("콘센트")) return "🔌";
        if (label.contains("와이파이")) return "📶";
        if (label.contains("분위기")) return "🌸";
        if (label.contains("접근") || label.contains("거리")) return "📍";
        if (label.contains("관심 없음") || label.contains("중요하지")) return "➖";
        return "☕";
    }

    private void saveSurveyToFirestore(ArrayList<String> tags, String priority) {
        if (savingSurvey) return;
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "로그인이 필요합니다.", Toast.LENGTH_SHORT).show();
            return;
        }
        String uid = currentUser.getUid();
        Map<String, Object> surveyData = new HashMap<>();
        surveyData.put("user_tags", new ArrayList<>(new java.util.LinkedHashSet<>(tags)));
        surveyData.put("priority_tag", priority);
        surveyData.put("survey_completed", true);
        surveyData.put("survey_completed_at", com.google.firebase.firestore.FieldValue.serverTimestamp());
        savingSurvey = true;
        btnNext.setEnabled(false);
        btnPrev.setEnabled(false);
        btnCloseSurvey.setEnabled(false);
        FirebaseFirestore.getInstance().collection("users").document(uid)
                .set(surveyData, SetOptions.merge())
                .addOnCompleteListener(task -> {
                    if (isFinishing() || isDestroyed()) return;
                    savingSurvey = false;
                    btnNext.setEnabled(true);
                    btnPrev.setEnabled(true);
                    btnCloseSurvey.setEnabled(true);
                    FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                    if (user == null || !uid.equals(user.getUid())) return;
                    if (!task.isSuccessful()) {
                        Toast.makeText(this, "설문 저장에 실패했습니다. 다시 시도해주세요.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    Intent next = new Intent(this, requiredSurvey ? MainActivity.class : RecommendCafeActivity.class);
                    if (requiredSurvey) next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(next);
                    finish();
                });
    }
}