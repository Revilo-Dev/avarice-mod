package com.revilodev.avarice.client;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

public final class SaleFeedbackClient {
    private static final long DURATION = 1_000_000_000L;
    private static final int MAX_PARTICLES = 96;
    private static final int TRAIL_SEGMENTS = 5;
    private static final Identifier COIN = texture("particle/currency/coin");
    private static final List<Sale> SALES = new ArrayList<>();

    private SaleFeedbackClient() { }

    public static void show(long amount) {
        if (amount > 0) SALES.add(new Sale(amount, System.nanoTime()));
    }

    public static void render(GuiGraphicsExtractor graphics, Font font, int left, int top) {
        long now = System.nanoTime();
        Iterator<Sale> iterator = SALES.iterator();
        while (iterator.hasNext()) {
            Sale sale = iterator.next();
            double progress = (now - sale.started) / (double) DURATION;
            if (progress >= 1.0D) {
                iterator.remove();
                continue;
            }
            if (!sale.played && progress >= 0.72D) {
                sale.played = true;
                if (Minecraft.getInstance().player != null) {
                    Minecraft.getInstance().player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.45F, 1.55F);
                }
            }
            double textProgress = Math.min(1.0D, progress / 0.55D);
            double textEase = 1.0D - Math.pow(1.0D - textProgress, 3.0D);
            int textAlpha = (int) (255 * (1.0D - Math.max(0.0D, (progress - 0.42D) / 0.58D)));
            int textScale = (int) Math.round(100 + 10 * Math.sin(Math.min(1.0D, progress * 5.0D) * Math.PI));
            String text = "+" + sale.amount;
            graphics.pose().pushMatrix();
            graphics.pose().translate(left + AvariceInventoryMenu.TRASH_X + 8.0F,
                    (float) (top + AvariceInventoryMenu.TRASH_Y - 8 - textEase * 18));
            graphics.pose().scale(textScale / 100.0F);
            graphics.text(font, text, -font.width(text) / 2, 0, textAlpha << 24 | 0xFFD84A, true);
            graphics.pose().popMatrix();

            int particles = (int) Math.min(MAX_PARTICLES, Math.max(8, Math.ceil(Math.sqrt(sale.amount) * 2.0D)));
            for (int index = 0; index < particles; index++) {
                double delay = index * 0.008D;
                double particleProgress = Math.max(0.0D, Math.min(1.0D, (progress - delay) / (1.0D - delay)));
                if (particleProgress <= 0) continue;
                for (int segment = TRAIL_SEGMENTS; segment >= 1; segment--) {
                    double trailProgress = particleProgress - segment * 0.035D;
                    if (trailProgress <= 0) continue;
                    double trailX = particleX(left, index, trailProgress);
                    double trailY = particleY(top, index, trailProgress);
                    int trailAlpha = 24 + (TRAIL_SEGMENTS - segment) * 18;
                    int trailSize = segment <= 2 ? 3 : 2;
                    graphics.fill((int) trailX - trailSize / 2, (int) trailY - trailSize / 2,
                            (int) trailX + trailSize, (int) trailY + trailSize, trailAlpha << 24 | 0xFFF07A);
                }
                double x = particleX(left, index, particleProgress);
                double y = particleY(top, index, particleProgress);
                graphics.pose().pushMatrix();
                graphics.pose().translate((float) x - 2.5F, (float) y - 2.5F);
                graphics.pose().scale(5F / 11F);
                graphics.blit(RenderPipelines.GUI_TEXTURED, COIN, 0, 0, 0, 0, 11, 11, 11, 11);
                graphics.pose().popMatrix();
            }
        }
    }

    private static double particleX(int left, int index, double progress) {
        double ease = 1.0D - (1.0D - progress) * (1.0D - progress);
        double arc = Math.sin(progress * Math.PI);
        double spread = (index % 11 - 5) * 3.0D;
        double wobble = Math.sin(index * 1.7D + progress * 6.0D) * 4.0D * arc;
        return left + AvariceInventoryMenu.TRASH_X + 6
                + (51 - AvariceInventoryMenu.TRASH_X - 6) * ease + (spread + wobble) * arc;
    }

    private static double particleY(int top, int index, double progress) {
        double ease = 1.0D - (1.0D - progress) * (1.0D - progress);
        double arc = Math.sin(progress * Math.PI);
        double verticalSpread = (index % 7 - 3) * 1.5D;
        double arcHeight = 24.0D + index % 5 * 2.0D;
        return top + AvariceInventoryMenu.TRASH_Y + 6
                + (66 - AvariceInventoryMenu.TRASH_Y - 6) * ease - (arcHeight - verticalSpread) * arc;
    }

    private static Identifier texture(String path) {
        return Identifier.fromNamespaceAndPath(Avarice.MODID, "textures/" + path + ".png");
    }

    private static final class Sale {
        private final long amount;
        private final long started;
        private boolean played;

        private Sale(long amount, long started) {
            this.amount = amount;
            this.started = started;
        }
    }
}
