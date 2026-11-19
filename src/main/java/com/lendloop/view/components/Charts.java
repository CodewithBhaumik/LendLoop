package com.lendloop.view.components;

import com.lendloop.model.PlatformStats;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lightweight custom-painted charts for the dashboards (no charting library needed). */
public final class Charts {

    private Charts() {
    }

    private static int niceMax(int max) {
        if (max <= 4) {
            return 4;
        }
        int step = (int) Math.ceil(max / 4.0);
        return step * 4;
    }

    /** Vertical bar chart with rounded bars and value labels. */
    public static class BarChart extends JComponent {
        private final Map<String, Integer> values;
        private final Map<String, Color> colors;
        private int hovered = -1;

        public BarChart(Map<String, Integer> values, Map<String, Color> colors) {
            this.values = new LinkedHashMap<>(values);
            this.colors = colors;
            setOpaque(false);
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int n = BarChart.this.values.size();
                    int slot = n == 0 ? -1 : (e.getX() - 36) / Math.max(1, (getWidth() - 36) / n);
                    hovered = slot >= 0 && slot < n ? slot : -1;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = -1;
                    repaint();
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(400, 240);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            int left = 36;
            int bottom = 30;
            int top = 18;
            int w = getWidth() - left;
            int h = getHeight() - bottom - top;
            int max = niceMax(values.values().stream().mapToInt(Integer::intValue).max().orElse(0));
            g2.setFont(Fonts.regular(11f));
            FontMetrics fm = g2.getFontMetrics();
            for (int i = 0; i <= 4; i++) {
                int y = top + h - h * i / 4;
                g2.setColor(i == 0 ? Theme.BORDER_STRONG : Theme.BORDER);
                g2.drawLine(left, y, left + w, y);
                String label = String.valueOf(max * i / 4);
                g2.setColor(Theme.TEXT_MUTED);
                g2.drawString(label, left - 10 - fm.stringWidth(label), y + fm.getAscent() / 2 - 1);
            }
            int n = values.size();
            if (n == 0) {
                g2.dispose();
                return;
            }
            int slot = w / n;
            int barW = Math.min(46, (int) (slot * 0.5));
            int i = 0;
            for (Map.Entry<String, Integer> e : values.entrySet()) {
                int x = left + i * slot + (slot - barW) / 2;
                int bh = (int) Math.round(h * (e.getValue() / (double) max));
                Color c = colors.getOrDefault(e.getKey(), Theme.PRIMARY);
                g2.setColor(i == hovered ? Theme.shade(c, 0.1) : c);
                if (bh > 0) {
                    g2.fill(ItemImage.topRounded(x, top + h - bh, barW, bh, Math.min(7, bh)));
                }
                g2.setFont(Fonts.semibold(12f));
                FontMetrics vfm = g2.getFontMetrics();
                String v = String.valueOf(e.getValue());
                g2.setColor(Theme.TEXT);
                g2.drawString(v, x + (barW - vfm.stringWidth(v)) / 2, top + h - bh - 6);
                g2.setFont(Fonts.regular(11.5f));
                FontMetrics lfm = g2.getFontMetrics();
                String label = TextWrap.ellipsize(e.getKey(), lfm, slot - 4);
                g2.setColor(i == hovered ? Theme.TEXT : Theme.TEXT_SECONDARY);
                g2.drawString(label, left + i * slot + (slot - lfm.stringWidth(label)) / 2, top + h + 20);
                i++;
            }
            g2.dispose();
        }
    }

    /** Smooth area chart for a daily series, with a hover marker. */
    public static class AreaChart extends JComponent {
        private final List<PlatformStats.DailyCount> data;
        private int hovered = -1;

        public AreaChart(List<PlatformStats.DailyCount> data) {
            this.data = data;
            setOpaque(false);
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    if (data.size() < 2) {
                        return;
                    }
                    double step = (getWidth() - 36 - 8) / (double) (data.size() - 1);
                    int idx = (int) Math.round((e.getX() - 36) / step);
                    hovered = Math.max(0, Math.min(data.size() - 1, idx));
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = -1;
                    repaint();
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(500, 240);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            int left = 36;
            int right = 8;
            int top = 16;
            int bottom = 28;
            int w = getWidth() - left - right;
            int h = getHeight() - top - bottom;
            int max = niceMax(data.stream().mapToInt(PlatformStats.DailyCount::count).max().orElse(0));
            g2.setFont(Fonts.regular(11f));
            FontMetrics fm = g2.getFontMetrics();
            for (int i = 0; i <= 4; i++) {
                int y = top + h - h * i / 4;
                g2.setColor(i == 0 ? Theme.BORDER_STRONG : Theme.BORDER);
                g2.drawLine(left, y, left + w, y);
                String label = String.valueOf(max * i / 4);
                g2.setColor(Theme.TEXT_MUTED);
                g2.drawString(label, left - 10 - fm.stringWidth(label), y + fm.getAscent() / 2 - 1);
            }
            if (data.size() < 2) {
                g2.dispose();
                return;
            }
            List<Point2D.Double> pts = new ArrayList<>();
            double step = w / (double) (data.size() - 1);
            for (int i = 0; i < data.size(); i++) {
                pts.add(new Point2D.Double(left + i * step, top + h - h * (data.get(i).count() / (double) max)));
            }
            Path2D.Double line = smooth(pts, top + h);
            Path2D.Double area = new Path2D.Double(line);
            area.lineTo(pts.get(pts.size() - 1).x, top + h);
            area.lineTo(pts.get(0).x, top + h);
            area.closePath();
            g2.setPaint(new GradientPaint(0, top, Theme.alpha(Theme.PRIMARY, 70), 0, top + h, Theme.alpha(Theme.PRIMARY, 0)));
            g2.fill(area);
            g2.setColor(Theme.PRIMARY);
            g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(line);

            // X labels: about five evenly spaced dates
            g2.setFont(Fonts.regular(11f));
            g2.setColor(Theme.TEXT_MUTED);
            int every = Math.max(1, data.size() / 5);
            for (int i = 0; i < data.size(); i += every) {
                String label = DateUtil.shortDate(data.get(i).day());
                g2.drawString(label, (int) pts.get(i).x - fm.stringWidth(label) / 2, top + h + 19);
            }

            if (hovered >= 0) {
                Point2D.Double p = pts.get(hovered);
                g2.setColor(Theme.alpha(Theme.PRIMARY, 60));
                g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f, new float[]{4f, 4f}, 0f));
                g2.drawLine((int) p.x, top, (int) p.x, top + h);
                g2.setColor(Color.WHITE);
                g2.fillOval((int) p.x - 6, (int) p.y - 6, 12, 12);
                g2.setColor(Theme.PRIMARY);
                g2.setStroke(new BasicStroke(3f));
                g2.drawOval((int) p.x - 5, (int) p.y - 5, 10, 10);
                PlatformStats.DailyCount dc = data.get(hovered);
                String tip = DateUtil.shortDate(dc.day()) + "  ·  " + dc.count() + (dc.count() == 1 ? " request" : " requests");
                g2.setFont(Fonts.semibold(12f));
                FontMetrics tfm = g2.getFontMetrics();
                int tw = tfm.stringWidth(tip) + 20;
                int tx = (int) Math.max(left, Math.min(left + w - tw, p.x - tw / 2.0));
                int ty = (int) Math.max(0, p.y - 40);
                g2.setColor(Theme.TEXT);
                g2.fill(Gfx.round(tx, ty, tw, 28, 8));
                g2.setColor(Color.WHITE);
                g2.drawString(tip, tx + 10, ty + (28 - tfm.getHeight()) / 2 + tfm.getAscent());
            }
            g2.dispose();
        }

        /** Smooth curve through the points (Catmull-Rom converted to cubic Beziers). */
        private static Path2D.Double smooth(List<Point2D.Double> p, double floor) {
            Path2D.Double path = new Path2D.Double();
            path.moveTo(p.get(0).x, p.get(0).y);
            for (int i = 0; i < p.size() - 1; i++) {
                Point2D.Double p0 = p.get(Math.max(0, i - 1));
                Point2D.Double p1 = p.get(i);
                Point2D.Double p2 = p.get(i + 1);
                Point2D.Double p3 = p.get(Math.min(p.size() - 1, i + 2));
                double c1x = p1.x + (p2.x - p0.x) / 6;
                double c1y = Math.min(floor, p1.y + (p2.y - p0.y) / 6);
                double c2x = p2.x - (p3.x - p1.x) / 6;
                double c2y = Math.min(floor, p2.y - (p3.y - p1.y) / 6);
                path.curveTo(c1x, c1y, c2x, c2y, p2.x, p2.y);
            }
            return path;
        }
    }

    /** Donut chart with the total in the centre. */
    public static class DonutChart extends JComponent {
        private final Map<String, Integer> values;
        private final Map<String, Color> colors;
        private final String caption;

        public DonutChart(Map<String, Integer> values, Map<String, Color> colors, String caption) {
            this.values = values;
            this.colors = colors;
            this.caption = caption;
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(180, 180);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            int size = Math.min(getWidth(), getHeight()) - 8;
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;
            int total = values.values().stream().mapToInt(Integer::intValue).sum();
            float thickness = size * 0.16f;
            double inset = thickness / 2;
            g2.setStroke(new BasicStroke(thickness, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g2.setColor(Theme.NEUTRAL_SOFT);
            g2.draw(new Arc2D.Double(x + inset, y + inset, size - thickness, size - thickness, 0, 360, Arc2D.OPEN));
            double start = 90;
            if (total > 0) {
                for (Map.Entry<String, Integer> e : values.entrySet()) {
                    double extent = -360.0 * e.getValue() / total;
                    if (extent == 0) {
                        continue;
                    }
                    g2.setColor(colors.getOrDefault(e.getKey(), Theme.PRIMARY));
                    double gapDeg = Math.abs(extent) > 6 ? 1.5 : 0;
                    g2.draw(new Arc2D.Double(x + inset, y + inset, size - thickness, size - thickness,
                            start - gapDeg / 2, extent + gapDeg, Arc2D.OPEN));
                    start += extent;
                }
            }
            g2.setFont(Fonts.bold(24f));
            FontMetrics fm = g2.getFontMetrics();
            String t = String.valueOf(total);
            g2.setColor(Theme.TEXT);
            g2.drawString(t, x + (size - fm.stringWidth(t)) / 2, y + size / 2 + 2);
            g2.setFont(Fonts.regular(11.5f));
            FontMetrics cfm = g2.getFontMetrics();
            g2.setColor(Theme.TEXT_MUTED);
            g2.drawString(caption, x + (size - cfm.stringWidth(caption)) / 2, y + size / 2 + 20);
            g2.dispose();
        }
    }
}
