package com.diettrainstar.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.List;

/**
 * 四页横向滑动容器：页面常驻不销毁，状态全部保留；
 * 支持跟手拖动、速度/距离判定吸附，以及由底部导航驱动的连续滚动。
 */
public final class SwipePager extends ViewGroup {
    public interface Listener {
        void onPageScroll(float position);
        void onPageSelected(int index);
        void onSettle(int index);
    }

    private final List<View> pages = new ArrayList<>();
    private Listener listener;
    private int currentPage = 0;
    private float scrollPos = 0f;
    private float downX, downY, startScrollPos;
    private int activePointerId = -1;
    private boolean dragging = false;
    private boolean settling = false;
    private ValueAnimator animator;
    private final int touchSlop;
    private VelocityTracker velocityTracker;

    public SwipePager(Context context) {
        super(context);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setClipChildren(true);
        setClipToPadding(true);
        setMotionEventSplittingEnabled(false);
    }

    public void setListener(Listener l) { this.listener = l; }

    public void addPage(View page) {
        pages.add(page);
        addView(page);
    }

    public int getPageCount() { return pages.size(); }
    public int getCurrentPage() { return currentPage; }
    public float getScrollPos() { return scrollPos; }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(width, height);
        int cw = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
        int ch = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY);
        for (View p : pages) p.measure(cw, ch);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t;
        for (View p : pages) {
            p.layout(0, 0, w, h);
        }
        applyPositions();
    }

    private void applyPositions() {
        int w = getWidth();
        for (int i = 0; i < pages.size(); i++) {
            pages.get(i).setTranslationX((i - scrollPos) * w);
        }
    }

    private float clampPos(float pos) {
        return Math.max(0f, Math.min(Math.max(0, pages.size() - 1), pos));
    }

    private void cancelAnimator() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        settling = false;
    }

    /** 由滑动、导航拖动或动画统一调用，更新页面位置并通知外部。 */
    private void applyScroll(float pos) {
        scrollPos = clampPos(pos);
        applyPositions();
        if (listener != null) listener.onPageScroll(scrollPos);
    }

    /** 底部导航拖动时调用：页面直接跟手。 */
    public void setFraction(float pos) {
        cancelAnimator();
        applyScroll(pos);
    }

    /** 底部导航松手时调用：按当前位置吸附到最近页。 */
    public void settleFromFraction(float pos) {
        cancelAnimator();
        applyScroll(pos);
        int target = Math.round(scrollPos);
        settleTo(target, true);
    }

    /** 点击标签或代码切页。 */
    public void setPage(int index, boolean animate) {
        cancelAnimator();
        int target = Math.max(0, Math.min(pages.size() - 1, index));
        if (animate) settleTo(target, true);
        else {
            applyScroll(target);
            commitPage(target);
        }
    }

    private void commitPage(int target) {
        if (target != currentPage) {
            currentPage = target;
            if (listener != null) listener.onPageSelected(target);
        }
        if (listener != null) listener.onSettle(target);
    }

    private void settleTo(int target, boolean animate) {
        target = Math.max(0, Math.min(pages.size() - 1, target));
        cancelAnimator();
        if (target != currentPage) {
            currentPage = target;
            if (listener != null) listener.onPageSelected(target);
        }
        final float from = scrollPos;
        final float to = target;
        if (!animate || Math.abs(to - from) < 0.001f) {
            applyScroll(to);
            if (listener != null) listener.onSettle(target);
            return;
        }
        settling = true;
        final int finalTarget = target;
        animator = ValueAnimator.ofFloat(from, to);
        animator.setDuration(280);
        animator.setInterpolator(new DecelerateInterpolator(1.8f));
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                applyScroll((Float) a.getAnimatedValue());
            }
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (animator == a) animator = null;
                settling = false;
                applyScroll(finalTarget);
                if (listener != null) listener.onSettle(finalTarget);
            }
            @Override public void onAnimationCancel(android.animation.Animator a) {
                settling = false;
            }
        });
        animator.start();
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                cancelAnimator();
                downX = ev.getX();
                downY = ev.getY();
                activePointerId = ev.getPointerId(0);
                startScrollPos = scrollPos;
                dragging = false;
                if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
                velocityTracker.clear();
                velocityTracker.addMovement(ev);
                return false;
            case MotionEvent.ACTION_MOVE: {
                if (velocityTracker != null) velocityTracker.addMovement(ev);
                int idx = ev.findPointerIndex(activePointerId);
                if (idx < 0) return false;
                float x = ev.getX(idx), y = ev.getY(idx);
                float dx = x - downX, dy = y - downY;
                if (!dragging && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy) * 1.15f) {
                    dragging = true;
                    downX = x;
                    downY = y;
                    startScrollPos = scrollPos;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                return dragging;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                recycleVelocity();
                return false;
            default:
                return false;
        }
    }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        if (pages.size() <= 1) return true;
        int action = ev.getActionMasked();
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(ev);
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                cancelAnimator();
                downX = ev.getX();
                downY = ev.getY();
                activePointerId = ev.getPointerId(0);
                startScrollPos = scrollPos;
                dragging = false;
                return true;
            case MotionEvent.ACTION_MOVE: {
                int idx = ev.findPointerIndex(activePointerId);
                if (idx < 0) return true;
                float x = ev.getX(idx), y = ev.getY(idx);
                float dx = x - downX;
                if (!dragging && Math.abs(dx) > touchSlop) {
                    dragging = true;
                    downX = x;
                    startScrollPos = scrollPos;
                    dx = 0;
                }
                if (dragging) {
                    int width = Math.max(1, getWidth());
                    applyScroll(startScrollPos - dx / width);
                }
                return true;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                int pointerIndex = ev.getActionIndex();
                if (ev.getPointerId(pointerIndex) == activePointerId) {
                    int newIdx = pointerIndex == 0 ? 1 : 0;
                    if (newIdx < ev.getPointerCount()) {
                        activePointerId = ev.getPointerId(newIdx);
                        downX = ev.getX(newIdx);
                        startScrollPos = scrollPos;
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                float velocityX = 0f;
                if (velocityTracker != null) {
                    velocityTracker.computeCurrentVelocity(1000);
                    velocityX = velocityTracker.getXVelocity(activePointerId);
                }
                float dx = ev.getX() - downX;
                int width = Math.max(1, getWidth());
                int target;
                if (dragging) {
                    if ((dx < -width * 0.16f || (velocityX < -750f && dx < -touchSlop * 2))) {
                        target = currentPage + 1;
                    } else if ((dx > width * 0.16f || (velocityX > 750f && dx > touchSlop * 2))) {
                        target = currentPage - 1;
                    } else {
                        target = Math.round(scrollPos);
                    }
                    target = Math.max(0, Math.min(pages.size() - 1, target));
                    dragging = false;
                    settleTo(target, true);
                }
                recycleVelocity();
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                if (dragging) {
                    dragging = false;
                    settleTo(Math.round(scrollPos), true);
                }
                recycleVelocity();
                return true;
            }
            default:
                return true;
        }
    }

    private void recycleVelocity() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancelAnimator();
        recycleVelocity();
    }
}
