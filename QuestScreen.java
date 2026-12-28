package com.darger.client;

import com.darger.Ability;
import com.darger.Net;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class QuestScreen extends Screen {
    private int ticks;

    public QuestScreen() {
        super(Text.literal("Задания Darger"));
    }

    @Override
    public void tick() {
        if (++ticks % 20 == 0) DargerClient.send(Net.REFRESH);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, 0xFFD700);
        Net.State s = DargerClient.state;
        if (s == null || !s.awake()) {
            context.drawCenteredTextWithShadow(textRenderer, "Сначала используйте ???", width / 2, height / 2, 0xAAAAAA);
            return;
        }
        int step = Math.min(22, (height - 30) / Ability.values().length);
        int x = Math.max(8, width / 2 - 150);
        for (Ability a : Ability.values()) {
            int i = a.ordinal();
            boolean done = s.progress()[i] >= a.goal;
            int y = 26 + i * step;
            String mark = s.selected() == i ? "> " : "";
            String status = done ? "Открыто" : Math.min(s.progress()[i], a.goal) + "/" + a.goal;
            context.drawTextWithShadow(textRenderer, mark + (i + 1) + ". " + a.title + " [" + status + "]",
                    x, y, done ? 0x55FF55 : 0xFFFFFF);
            context.drawTextWithShadow(textRenderer, a.quest + (a.cooldown > 0 ? " · КД " + a.cooldown + "с" : ""),
                    x + 12, y + 10, 0x999999);
        }
    }
}
