package io.github.pulsecps;

import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlScreen.*;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.system.MemoryUtil;

final class MediaPicker {
    // SDL can call back on a worker thread. Copy the path before SDL frees the file list.
    private static final class Picker {
        static java.util.function.Consumer<Path> target;
        static final SDL_DialogFileCallback callback=SDL_DialogFileCallback.create((ctx,list,index)->{
            long first=list==0?0:MemoryUtil.memGetAddress(list);
            String path=first==0?null:MemoryUtil.memUTF8(first);
            Minecraft.getInstance().execute(()->{
                var editor=target;target=null;
                if(editor==null)return;
                if(list==0)Phl.notice("Перетащите файл в окно игры");
                else if(path!=null)try{editor.accept(Path.of(path));}
                catch(RuntimeException e){Phl.notice("Не удалось открыть путь");}
            });
        });
    }
    static void pick(java.util.function.Consumer<Path> consumer){
        if(Picker.target!=null){Phl.notice("Выбор файла уже открыт");return;}
        Picker.target=consumer;
        try{
            SDLDialog.SDL_ShowOpenFileDialog(Picker.callback,0,Minecraft.getInstance().getWindow().handle(),
                    null,(String)null,false);
        }catch(RuntimeException | LinkageError e){Picker.target=null;Phl.notice("Перетащите файл в окно игры");}
    }
}
