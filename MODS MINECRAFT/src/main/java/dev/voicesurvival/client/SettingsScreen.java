package dev.voicesurvival.client;

import dev.voicesurvival.VoiceSurvival;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import javax.sound.sampled.Mixer;
import java.util.ArrayList;
import java.util.List;

public class SettingsScreen extends Screen {
    private final Screen parent;private int limit,cooldown,threshold,minutes,micIndex;private float speed;private boolean deleteConsent;
    private List<Mixer.Info> microphones;private ButtonWidget speech,silence,deaths,duration,mobSpeed,mic,delete,defaults,save,back;private String status="";
    public SettingsScreen(Screen parent){super(Text.literal("Voice Survival — Настройки"));this.parent=parent;limit=VoiceSurvivalClient.limit;cooldown=VoiceSurvivalClient.cooldown;threshold=VoiceSurvivalClient.deathThreshold;minutes=VoiceSurvivalClient.hellMinutes;speed=VoiceSurvivalClient.mobSpeed;deleteConsent=VoiceSurvivalClient.deleteConsent;}
    @Override protected void init(){
        microphones=new ArrayList<>(ClientSettings.microphones());micIndex=0;String saved=ClientSettings.microphone();for(int i=0;i<microphones.size();i++)if(microphones.get(i).getName().equals(saved))micIndex=i+1;
        int gap=5,w=Math.min(360,width-16),col=(w-gap)/2,x=(width-w)/2,y=Math.max(16,(height-176)/2);
        speech=button(labelSpeech(),x,y,col,20,b->{limit=limit>=60?5:limit+1;speech.setMessage(labelSpeech());});silence=button(labelCooldown(),x+col+gap,y,col,20,b->{cooldown=cooldown>=15?1:cooldown+1;silence.setMessage(labelCooldown());});
        deaths=button(labelDeaths(),x,y+24,col,20,b->{threshold=threshold>=10?1:threshold+1;deaths.setMessage(labelDeaths());});duration=button(labelDuration(),x+col+gap,y+24,col,20,b->{minutes=minutes>=30?1:minutes+1;duration.setMessage(labelDuration());});
        mobSpeed=button(labelSpeed(),x,y+48,col,20,b->{speed=speed>=5f?1f:Math.round((speed+.25f)*100f)/100f;mobSpeed.setMessage(labelSpeed());});
        mic=button(labelMic(),x+col+gap,y+48,col,20,b->{micIndex=(micIndex+1)%(microphones.size()+1);mic.setMessage(labelMic());});
        delete=button(labelDelete(),x,y+72,w,20,b->{if(deleteConsent){deleteConsent=false;delete.setMessage(labelDelete());status="Удаление мира выключено.";}else if(client.getServer()!=null){String worldName=client.getServer().getSaveProperties().getLevelName();client.setScreen(new ConfirmWorldDeletionScreen(this,worldName,accepted->{if(accepted){deleteConsent=true;delete.setMessage(labelDelete());status="Подтверждение сохранится после нажатия «Сохранить».";}client.setScreen(this);}));}else status="Подключитесь к одиночному миру, чтобы подтвердить удаление.";});
        defaults=button(Text.literal("По умолчанию"),x,y+96,col,20,b->{limit=30;cooldown=5;threshold=3;minutes=5;speed=2f;deleteConsent=false;speech.setMessage(labelSpeech());silence.setMessage(labelCooldown());deaths.setMessage(labelDeaths());duration.setMessage(labelDuration());mobSpeed.setMessage(labelSpeed());delete.setMessage(labelDelete());status="Выбраны стандартные значения.";});
        save=button(Text.literal("Сохранить"),x+col+gap,y+96,col,20,b->saveSettings());
        back=button(Text.literal("Назад"),x,y+120,w,20,b->client.setScreen(parent));
        addDrawableChild(speech);addDrawableChild(silence);addDrawableChild(deaths);addDrawableChild(duration);addDrawableChild(mobSpeed);addDrawableChild(mic);addDrawableChild(delete);addDrawableChild(defaults);addDrawableChild(save);addDrawableChild(back);
    }
    private ButtonWidget button(Text label,int x,int y,int w,int h,java.util.function.Consumer<ButtonWidget> action){return ButtonWidget.builder(label,b->action.accept(b)).dimensions(x,y,w,h).build();}
    private Text labelSpeech(){return Text.literal("Лимит речи: "+limit+" с");}private Text labelCooldown(){return Text.literal("Перезарядка: "+cooldown+" с");}
    private Text labelDeaths(){return Text.literal("Смертей до Hell: "+threshold);}private Text labelDuration(){return Text.literal("Длительность Hell: "+minutes+" мин");}
    private Text labelSpeed(){return Text.literal(String.format("Скорость мобов: ×%.2f",speed));}
    private Text labelMic(){String n=micIndex==0?"По умолчанию":microphones.get(micIndex-1).getName();if(n.length()>24)n=n.substring(0,21)+"...";return Text.literal("Микрофон: "+n);}
    private Text labelDelete(){return Text.literal("Удалить мир при проигрыше: "+(deleteConsent?"ДА":"НЕТ"));}
    private void saveSettings(){ClientSettings.setMicrophone(micIndex==0?"":microphones.get(micIndex-1).getName());ClientSettings.save();if(client.player!=null&&client.getNetworkHandler()!=null)ClientPlayNetworking.send(new VoiceSurvival.Config(limit,cooldown,threshold,minutes,speed,false,deleteConsent));VoiceSurvivalClient.restartCapture();status="Настройки сохранены.";save.setMessage(Text.literal(status));}
    @Override public void render(net.minecraft.client.gui.DrawContext c,int mx,int my,float d){super.render(c,mx,my,d);if(!status.isEmpty())c.drawCenteredTextWithShadow(textRenderer,status,width/2,height-24,0xFFFFFFFF);}
    @Override public void close(){client.setScreen(parent);}
}
