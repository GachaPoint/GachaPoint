package ru.menshovanton.gachapoint.ui.fragment.help;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import java.util.ArrayList;
import java.util.List;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.ui.common.ChromeCustomTabsHelper;

public class HelpView extends Fragment {

    private HelpViewModel viewModel;
    private ImageButton back;
    private View kbCard;
    private View rowPulls;
    private View rowCalendar;
    private View rowSavings;
    private View rowPity;
    private View row5050;
    private View rowWeapon;
    private final List<ValueAnimator> activeAnimators = new ArrayList<>();

    public HelpView() {}

    public static HelpView newInstance() {
        return new HelpView();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_help, container, false);
        back = view.findViewById(R.id.btn_back);
        kbCard = view.findViewById(R.id.mcv_help_kb);
        rowPulls = view.findViewById(R.id.row_help_pulls);
        rowCalendar = view.findViewById(R.id.row_help_calendar);
        rowSavings = view.findViewById(R.id.row_help_savings);
        rowPity = view.findViewById(R.id.row_help_pity);
        row5050 = view.findViewById(R.id.row_help_5050);
        rowWeapon = view.findViewById(R.id.row_help_weapon);
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(HelpViewModel.class);

        if (back != null) {
            back.setOnClickListener(v -> viewModel.onBackToMenuClicked());
        }
        if (kbCard != null) {
            kbCard.setOnClickListener(v -> ChromeCustomTabsHelper.openUrl(requireContext(), getString(R.string.kb_url)));
        }

        bindHelpRow(rowPulls, R.string.help_feature_pulls_title, R.string.help_feature_pulls_detail, R.drawable.icon_journal);
        bindHelpRow(rowCalendar, R.string.help_feature_calendar_title, R.string.help_feature_calendar_detail, R.drawable.icon_calendar);
        bindHelpRow(rowSavings, R.string.help_faq_savings_title, R.string.help_faq_savings_detail, R.drawable.icon_piggy_bank);
        bindHelpRow(rowPity, R.string.help_mech_pity_title, R.string.help_mech_pity_detail, R.drawable.icon_calculator);
        bindHelpRow(row5050, R.string.help_mech_5050_title, R.string.help_mech_5050_detail, R.drawable.icon_percent);
        bindHelpRow(rowWeapon, R.string.help_mech_weapon_title, R.string.help_mech_weapon_detail, R.drawable.icon_sword);

        observeViewModel();
    }

    private void bindHelpRow(@Nullable View rowView, int titleResId, int contentResId, int iconResId) {
        if (rowView == null) return;

        View header = rowView.findViewById(R.id.header_help_section);
        ImageView icon = rowView.findViewById(R.id.iv_section_icon);
        TextView title = rowView.findViewById(R.id.tv_section_title);
        ImageView chevron = rowView.findViewById(R.id.iv_chevron);
        View expandableContent = rowView.findViewById(R.id.ll_expandable_content);
        TextView content = rowView.findViewById(R.id.tv_section_content);

        icon.setImageResource(iconResId);
        title.setText(titleResId);
        content.setText(contentResId);

        final boolean[] expanded = {false};
        header.setOnClickListener(v -> {
            expanded[0] = !expanded[0];
            animateToggle(rowView, expandableContent, expanded[0]);
            chevron.animate().rotation(expanded[0] ? 180f : 0f).setDuration(220).start();
        });
    }

    private void animateToggle(@NonNull View container, @NonNull View expandableContent, boolean expand) {
        if (expand) {
            int parentWidth = container.getWidth();
            if (parentWidth <= 0) {
                expandableContent.setAlpha(1f);
                expandableContent.setVisibility(View.VISIBLE);
                return;
            }
            int widthSpec = View.MeasureSpec.makeMeasureSpec(parentWidth, View.MeasureSpec.EXACTLY);
            int heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
            expandableContent.measure(widthSpec, heightSpec);
            int targetHeight = expandableContent.getMeasuredHeight();

            ViewGroup.LayoutParams lp = expandableContent.getLayoutParams();
            lp.height = 0;
            expandableContent.setLayoutParams(lp);
            expandableContent.setAlpha(0f);
            expandableContent.setVisibility(View.VISIBLE);

            ValueAnimator animator = ValueAnimator.ofInt(0, targetHeight);
            animator.setDuration(220);
            animator.setInterpolator(new FastOutSlowInInterpolator());
            animator.addUpdateListener(anim -> {
                ViewGroup.LayoutParams params = expandableContent.getLayoutParams();
                params.height = (int) anim.getAnimatedValue();
                expandableContent.setLayoutParams(params);
                expandableContent.setAlpha(anim.getAnimatedFraction());
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    ViewGroup.LayoutParams params = expandableContent.getLayoutParams();
                    params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    expandableContent.setLayoutParams(params);
                    expandableContent.setAlpha(1f);
                    activeAnimators.remove(animator);
                }
            });
            activeAnimators.add(animator);
            animator.start();
        } else {
            int startHeight = expandableContent.getHeight();
            if (startHeight <= 0) {
                expandableContent.setVisibility(View.GONE);
                return;
            }

            ValueAnimator animator = ValueAnimator.ofInt(startHeight, 0);
            animator.setDuration(200);
            animator.setInterpolator(new FastOutSlowInInterpolator());
            animator.addUpdateListener(anim -> {
                ViewGroup.LayoutParams params = expandableContent.getLayoutParams();
                params.height = (int) anim.getAnimatedValue();
                expandableContent.setLayoutParams(params);
                expandableContent.setAlpha(1f - anim.getAnimatedFraction());
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    expandableContent.setVisibility(View.GONE);
                    ViewGroup.LayoutParams params = expandableContent.getLayoutParams();
                    params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    expandableContent.setLayoutParams(params);
                    expandableContent.setAlpha(1f);
                    activeAnimators.remove(animator);
                }
            });
            activeAnimators.add(animator);
            animator.start();
        }
    }

    private void observeViewModel() {
        viewModel.getNavigateToMenuEvent().observe(getViewLifecycleOwner(), unused ->
                NavHostFragment.findNavController(this).popBackStack());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ValueAnimator animator : new ArrayList<>(activeAnimators)) {
            animator.cancel();
        }
        activeAnimators.clear();
        back = null;
        kbCard = null;
        rowPulls = null;
        rowCalendar = null;
        rowSavings = null;
        rowPity = null;
        row5050 = null;
        rowWeapon = null;
    }
}
