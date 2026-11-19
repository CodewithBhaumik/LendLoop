package com.lendloop.view.components;

import javax.swing.JPanel;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

/**
 * Panel that arranges equal-sized cards in as many columns as fit, stretching them to
 * use the full width. Resizing the window reflows the grid (responsive layout).
 */
public class ResponsiveGrid extends JPanel {

    private int lastColumns = -1;

    public ResponsiveGrid(int minCellWidth, int cellHeight, int gap) {
        super(new GridLayoutManager(minCellWidth, cellHeight, gap));
        setOpaque(false);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int columns = ((GridLayoutManager) getLayout()).columns(getWidth());
                if (columns != lastColumns) {
                    lastColumns = columns;
                    revalidate();
                }
            }
        });
    }

    private static final class GridLayoutManager implements LayoutManager {
        private final int minCellWidth;
        private final int cellHeight;
        private final int gap;

        GridLayoutManager(int minCellWidth, int cellHeight, int gap) {
            this.minCellWidth = minCellWidth;
            this.cellHeight = cellHeight;
            this.gap = gap;
        }

        int columns(int width) {
            return Math.max(1, (width + gap) / (minCellWidth + gap));
        }

        @Override
        public void layoutContainer(Container parent) {
            Insets in = parent.getInsets();
            int width = parent.getWidth() - in.left - in.right;
            int cols = columns(width);
            int cellWidth = (width - (cols - 1) * gap) / cols;
            Component[] children = parent.getComponents();
            for (int i = 0; i < children.length; i++) {
                int row = i / cols;
                int col = i % cols;
                children[i].setBounds(in.left + col * (cellWidth + gap), in.top + row * (cellHeight + gap), cellWidth, cellHeight);
            }
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Insets in = parent.getInsets();
            int width = parent.getWidth() > 0 ? parent.getWidth() - in.left - in.right : (minCellWidth + gap) * 3;
            int cols = columns(width);
            int n = parent.getComponentCount();
            int rows = (n + cols - 1) / cols;
            int height = rows == 0 ? 0 : rows * cellHeight + (rows - 1) * gap;
            return new Dimension(minCellWidth, height + in.top + in.bottom);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension(minCellWidth, cellHeight);
        }

        @Override
        public void addLayoutComponent(String name, Component comp) {
        }

        @Override
        public void removeLayoutComponent(Component comp) {
        }
    }
}
