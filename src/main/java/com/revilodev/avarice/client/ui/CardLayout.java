package com.revilodev.avarice.client.ui;

public record CardLayout(float cardWidth, float cardHeight, int visible, float handY, float panelY) {
    public static CardLayout of(int width, int height) {
        float cardWidth = Math.min(58, Math.max(30, (height - 95) / 4F));
        float cardHeight = cardWidth * 103 / 76;
        int visible = Math.max(1, (int)((Math.min(600, width - 24) + 4) / (cardWidth + 4)));
        float handY = Math.max(28, height / 2F - 39);
        float panelY = Math.min(height - cardHeight - 60, handY + cardHeight + 14);
        return new CardLayout(cardWidth, cardHeight, visible, Math.min(handY, panelY - cardHeight - 14), panelY);
    }
    public float x(int local, int count, int width) {
        int shown = Math.min(visible, count);
        return (width - shown * cardWidth - Math.max(0, shown - 1) * 4) / 2F + local * (cardWidth + 4);
    }
}
