package io.github.pulsecps;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.*;

/** Optional Fabric entry point. No socket, recorder, microphone, PTT or server changes. */
public final class PhlVoicePlugin implements VoicechatPlugin {
    @Override public String getPluginId(){return "pulsecps";}

    @Override public void registerEvents(EventRegistration events){
        ArenaVoice.connect(()->"Нет подключения к Simple Voice Chat");
        events.registerEvent(ClientVoicechatConnectionEvent.class,event->{
            if(!event.isConnected()){
                ArenaVoice.connect(()->"Нет подключения к Simple Voice Chat");
                return;
            }
            var api=event.getVoicechat();
            ArenaVoice.connect(()->{
                if(api.isDisconnected())return "Нет подключения к Simple Voice Chat";
                if(api.isDisabled())return "Включите Simple Voice Chat";
                if(api.getGroup()!=null)return "Выйдите из группы для сигналов по радиусу";
                if(api.isWhisperKeyPressed())return "Отпустите клавишу шёпота";
                return "";
            });
        });
        events.registerEvent(ClientReceiveSoundEvent.EntitySound.class,event->{
            if(!event.isWhispering())ArenaVoice.nearby(event.getEntityId());
        });
        events.registerEvent(MergeClientSoundEvent.class,event->{
            short[] packet=ArenaVoice.next();
            if(packet!=null)event.mergeAudio(packet);
        });
    }
}
