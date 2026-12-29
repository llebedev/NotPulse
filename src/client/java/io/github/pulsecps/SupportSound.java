package io.github.pulsecps;

import static io.github.pulsecps.PhlApi.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.*;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

final class SupportSound extends AbstractSoundInstance {
        private final byte[] data;
        SupportSound(byte[] data,float volume){
            super(Identifier.fromNamespaceAndPath("pulsecps","phl.support_cue"),SoundSource.MASTER,SoundInstance.createUnseededRandom());
            this.data=data;this.volume=volume;
            relative=true;attenuation=SoundInstance.Attenuation.NONE;
        }
        @Override public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary library,Identifier path,boolean loop){
            return CompletableFuture.supplyAsync(()->{
                try{
                    return new JOrbisAudioStream(new ByteArrayInputStream(data));
                }catch(IOException ex){throw new CompletionException(ex);}
            });
        }
    }
