package com.lendloop.view.components;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.DoubleConsumer;

/** Tiny animation toolkit built on {@link javax.swing.Timer} (runs on the Swing thread). */
public final class Anim {

    private Anim() {
    }

    /** Runs an eased 0..1 animation over the given duration. */
    public static Timer run(int durationMs, DoubleConsumer frame, Runnable done) {
        long start = System.nanoTime();
        Timer timer = new Timer(15, null);
        timer.addActionListener(e -> {
            double t = Math.min(1, (System.nanoTime() - start) / 1_000_000.0 / durationMs);
            frame.accept(easeOut(t));
            if (t >= 1) {
                timer.stop();
                if (done != null) {
                    done.run();
                }
            }
        });
        timer.setInitialDelay(0);
        timer.start();
        return timer;
    }

    public static double easeOut(double t) {
        return 1 - Math.pow(1 - t, 3);
    }

    /**
     * Smoothly animated hover state (0 = idle, 1 = hovered) for a component and all its
     * children: moving the mouse between children does not flicker the hover off.
     */
    public static final class Hover {

        private final JComponent target;
        private final Timer timer;
        private double value;
        private double goal;
        private Runnable onChange;

        private Hover(JComponent target) {
            this.target = target;
            this.timer = new Timer(15, e -> step());
        }

        public static Hover install(JComponent target) {
            Hover hover = new Hover(target);
            hover.attach(target);
            return hover;
        }

        /** Also listen on children added later (call after building the component). */
        public void attach(Component c) {
            MouseAdapter adapter = new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    setHovered(true);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    // Still inside the target (e.g. moved onto a child)? Then stay hovered.
                    if (target.isShowing()) {
                        java.awt.Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), target);
                        if (target.contains(p)) {
                            return;
                        }
                    }
                    setHovered(false);
                }
            };
            addRecursively(c, adapter);
        }

        private static void addRecursively(Component c, MouseAdapter adapter) {
            c.addMouseListener(adapter);
            if (c instanceof Container) {
                for (Component child : ((Container) c).getComponents()) {
                    addRecursively(child, adapter);
                }
            }
        }

        public void setHovered(boolean hovered) {
            double newGoal = hovered ? 1 : 0;
            if (newGoal != goal) {
                goal = newGoal;
                timer.start();
            }
        }

        public boolean isHovered() {
            return goal > 0.5;
        }

        public double value() {
            return value;
        }

        public void onChange(Runnable r) {
            this.onChange = r;
        }

        private void step() {
            value += (goal - value) * 0.25;
            if (Math.abs(goal - value) < 0.02) {
                value = goal;
                timer.stop();
            }
            target.repaint();
            if (onChange != null) {
                onChange.run();
            }
        }
    }
}
