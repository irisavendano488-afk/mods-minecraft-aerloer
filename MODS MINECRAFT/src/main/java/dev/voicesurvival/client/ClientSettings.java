package dev.voicesurvival.client;

import net.fabricmc.loader.api.FabricLoader;
import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Local-only options. Only the chosen device name is stored here; no audio is written. */
public final class ClientSettings {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("voice-survival.properties");
    private static final AudioFormat FORMAT = new AudioFormat(16000,16,1,true,false);
    private static volatile String microphone = "";
    private ClientSettings() {}
    public static String microphone() { return microphone; }
    public static void setMicrophone(String name) { microphone = name; }
    public static void load() {
        Properties p=new Properties();
        try(InputStream in=Files.newInputStream(FILE)){p.load(in);microphone=p.getProperty("microphone","");}catch(IOException ignored){}
    }
    public static void save() {
        Properties p=new Properties();p.setProperty("microphone",microphone);
        try { Files.createDirectories(FILE.getParent());try(OutputStream out=Files.newOutputStream(FILE)){p.store(out,"Voice Survival local settings");} }
        catch(IOException e){System.err.println("[Voice Survival] Could not save local settings: "+e.getMessage());}
    }
    public static List<Mixer.Info> microphones() {
        List<Mixer.Info> result=new ArrayList<>();
        for(Mixer.Info info:AudioSystem.getMixerInfo())try{if(AudioSystem.getMixer(info).isLineSupported(new DataLine.Info(TargetDataLine.class,FORMAT)))result.add(info);}catch(Exception ignored){}
        return result;
    }
    static TargetDataLine openMicrophone() throws LineUnavailableException {
        String wanted=microphone;
        if(!wanted.isEmpty())for(Mixer.Info info:AudioSystem.getMixerInfo())if(info.getName().equals(wanted)){
            Mixer mixer=AudioSystem.getMixer(info);TargetDataLine line=(TargetDataLine)mixer.getLine(new DataLine.Info(TargetDataLine.class,FORMAT));line.open(FORMAT,640);return line;
        }
        TargetDataLine line=AudioSystem.getTargetDataLine(FORMAT);line.open(FORMAT,640);return line;
    }
}
