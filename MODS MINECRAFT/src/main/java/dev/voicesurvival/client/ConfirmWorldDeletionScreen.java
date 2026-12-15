package dev.voicesurvival.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import java.util.function.Consumer;

/** Explicit, per-world confirmation required before enabling deletion on Hell-phase loss. */
public class ConfirmWorldDeletionScreen extends Screen {
    private final Screen parent;private final String worldName;private final Consumer<Boolean> result;
    public ConfirmWorldDeletionScreen(Screen parent,String worldName,Consumer<Boolean> result){super(Text.literal("Подтверждение удаления мира"));this.parent=parent;this.worldName=worldName;this.result=result;}
    @Override protected void init(){int w=110,x=width/2-115,y=height/2+24;addDrawableChild(ButtonWidget.builder(Text.literal("Подтверждаю"),b->result.accept(true)).dimensions(x,y,w,20).build());addDrawableChild(ButtonWidget.builder(Text.literal("Отмена"),b->result.accept(false)).dimensions(x+120,y,w,20).build());}
    @Override public void render(DrawContext c,int mx,int my,float d){renderBackground(c,mx,my,d);super.render(c,mx,my,d);int x=width/2;c.drawCenteredTextWithShadow(textRenderer,"При смерти во время Hell-фазы будет удалён",x,height/2-56,0xFFFF5555);c.drawCenteredTextWithShadow(textRenderer,"только этот мир: «"+worldName+"».",x,height/2-42,0xFFFF5555);c.drawCenteredTextWithShadow(textRenderer,"Это действие необратимо.",x,height/2-28,0xFFFF5555);c.drawCenteredTextWithShadow(textRenderer,"Включить это правило для текущего мира?",x,height/2-14,0xFFFFFFFF);}
    @Override public void close(){result.accept(false);}
}
