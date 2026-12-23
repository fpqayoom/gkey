package com.adiraimaji.customkeyboard.suggestions;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Lays its children out left to right and wraps them onto new lines, like
    text. Used by the expanded suggestion panel. */
public final class FlowLayout extends ViewGroup
{
  private int _hgap = 0;
  private int _vgap = 0;

  public FlowLayout(Context c)
  {
    super(c);
  }

  public void set_gaps(int horizontal_px, int vertical_px)
  {
    _hgap = horizontal_px;
    _vgap = vertical_px;
    requestLayout();
  }

  @Override
  protected void onMeasure(int wspec, int hspec)
  {
    int max_w = MeasureSpec.getSize(wspec) - getPaddingLeft() - getPaddingRight();
    int x = 0, y = 0, line_h = 0, used_w = 0;
    for (int i = 0; i < getChildCount(); i++)
    {
      View c = getChildAt(i);
      if (c.getVisibility() == GONE)
        continue;
      c.measure(MeasureSpec.makeMeasureSpec(max_w, MeasureSpec.AT_MOST),
          MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
      int cw = c.getMeasuredWidth(), ch = c.getMeasuredHeight();
      if (x > 0 && x + cw > max_w)
      {
        x = 0;
        y += line_h + _vgap;
        line_h = 0;
      }
      x += cw + _hgap;
      used_w = Math.max(used_w, x - _hgap);
      line_h = Math.max(line_h, ch);
    }
    int h = y + line_h + getPaddingTop() + getPaddingBottom();
    int w = (MeasureSpec.getMode(wspec) == MeasureSpec.EXACTLY)
      ? MeasureSpec.getSize(wspec)
      : used_w + getPaddingLeft() + getPaddingRight();
    setMeasuredDimension(w, resolveSize(h, hspec));
  }

  @Override
  protected void onLayout(boolean changed, int l, int t, int r, int b)
  {
    int max_w = r - l - getPaddingLeft() - getPaddingRight();
    int x = 0, y = 0, line_h = 0;
    for (int i = 0; i < getChildCount(); i++)
    {
      View c = getChildAt(i);
      if (c.getVisibility() == GONE)
        continue;
      int cw = c.getMeasuredWidth(), ch = c.getMeasuredHeight();
      if (x > 0 && x + cw > max_w)
      {
        x = 0;
        y += line_h + _vgap;
        line_h = 0;
      }
      int left = getPaddingLeft() + x;
      int top = getPaddingTop() + y;
      c.layout(left, top, left + cw, top + ch);
      x += cw + _hgap;
      line_h = Math.max(line_h, ch);
    }
  }
}
