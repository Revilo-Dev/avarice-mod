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
    private static final long DURATION = 520_000_000L;
    private static final Identifier COIN = texture("particle/currency/coin");
    private static final Identifier[] GLITTER = {
            texture("particle/glitter/glitter01"), texture("particle/glitter/glitter02"),
            texture("particle/glitter/glitter03"), texture("particle/glitter/glitter04"),
            texture("particle/glitter/glitter05"), texture("particle/glitter/glitter06")
    };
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
                Minecraft.getInstance().player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.45F, 1.55F);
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

            int particles = (int) Math.min(24, Math.max(4, Math.ceil(Math.sqrt(sale.amount))));
            for (int index = 0; index < particles; index++) {
                double particleProgress = Math.max(0.0D, Math.min(1.0D, (progress - index * 0.018D) / 0.72D));
                if (particleProgress <= 0) continue;
                double ease = particleProgress * particleProgress * (3.0D - 2.0D * particleProgress);
                double sway = Math.sin((index * 1.7D) + particleProgress * 7.0D) * (1.0D - ease) * 8.0D;
                double x = left + AvariceInventoryMenu.TRASH_X + 6 + (51 - AvariceInventoryMenu.TRASH_X - 6) * ease + sway;
                double y = top + AvariceInventoryMenu.TRASH_Y + 6 + (66 - AvariceInventoryMenu.TRASH_Y - 6) * ease
                        - Math.sin(particleProgress * Math.PI) * 18;
                if (particleProgress < 0.8D) {
                    int trailAlpha = (int) (105 * (1.0D - particleProgress / 0.8D));
                    graphics.fill((int) x - 3, (int) y + 2, (int) x + 4, (int) y + 9,
                            trailAlpha << 24 | 0x7A2C9E);
                }
                graphics.blit(RenderPipelines.GUI_TEXTURED, COIN, (int) x - 2, (int) y - 2, 0, 0, 5, 5, 5, 5);
                if (particleProgress < 0.8D) {
                    int glitter = (index + (int) (progress * 30)) % GLITTER.length;
                    graphics.blit(RenderPipelines.GUI_TEXTURED, GLITTER[glitter], (int) x - 2, (int) y + 3,
                            0, 0, 5, 5, 5, 5);
                }
            }
        }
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
