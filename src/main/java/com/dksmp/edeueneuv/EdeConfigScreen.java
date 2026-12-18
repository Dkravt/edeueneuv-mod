package com.dksmp.edeueneuv;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import java.util.function.IntConsumer;

public class EdeConfigScreen extends Screen {
    private final Screen parent;
    public EdeConfigScreen(Screen parent){ super(Text.literal("EDEUENEUV")); this.parent=parent; }
    @Override protected void init(){
        int x=width/2-100, y=height/6;
        addDrawableChild(new ConfigSlider(x,y,200,"Скорость зелёной стрелы (блоков/с)",5,60,EdeConfig.eyeSpeed,v->EdeConfig.eyeSpeed=v));
        addDrawableChild(new ConfigSlider(x,y+28,200,"Время полёта стрелы (сек)",2,20,EdeConfig.eyeSeconds,v->EdeConfig.eyeSeconds=v));
        addDrawableChild(new ConfigSlider(x,y+56,200,"Макс. скорость Сандевистана (блоков/с)",5,30,EdeConfig.sandMaxSpeed,v->EdeConfig.sandMaxSpeed=v));
        addDrawableChild(new ConfigSlider(x,y+84,200,"Копий в шлейфе Сандевистана",20,36,EdeConfig.sandTrailGhosts,v->EdeConfig.sandTrailGhosts=v));
        addDrawableChild(new ConfigSlider(x,y+112,200,"Копий пассивного уклонения",4,20,EdeConfig.sandGhosts,v->EdeConfig.sandGhosts=v));
        addDrawableChild(ButtonWidget.builder(camLabel(),b->{EdeConfig.realArrowCam=!EdeConfig.realArrowCam;b.setMessage(camLabel());}).dimensions(x,y+140,200,20).build());
        addDrawableChild(ButtonWidget.builder(dodgeLabel(),b->{EdeConfig.passiveDodge=!EdeConfig.passiveDodge;b.setMessage(dodgeLabel());}).dimensions(x,y+168,200,20).build());
        addDrawableChild(ButtonWidget.builder(modelLabel(),b->{EdeConfig.showSandevistanModel=!EdeConfig.showSandevistanModel;b.setMessage(modelLabel());}).dimensions(x,y+196,200,20).build());
        addDrawableChild(new ConfigSlider(x,y+224,200,"HUD Сандевистана: слева направо",0,500,EdeConfig.sandevistanHudX,v->EdeConfig.sandevistanHudX=v));
        addDrawableChild(ButtonWidget.builder(Text.literal("Готово"),b->close()).dimensions(x,height-40,200,20).build());
    }
    private static Text camLabel(){return Text.literal("Камера от лица настоящей стрелы: "+(EdeConfig.realArrowCam?"ВКЛ":"ВЫКЛ"));}
    private static Text dodgeLabel(){return Text.literal("Пассивный уворот: "+(EdeConfig.passiveDodge?"ВКЛ":"ВЫКЛ"));}
    private static Text modelLabel(){return Text.literal("3D-модель DK Sandevistan: "+(EdeConfig.showSandevistanModel?"ВКЛ":"ВЫКЛ"));}
    @Override public void render(DrawContext c,int mx,int my,float d){super.render(c,mx,my,d);c.drawCenteredTextWithShadow(textRenderer,title,width/2,20,0xFFFFFF);}
    @Override public void close(){EdeConfig.save();client.setScreen(parent);}
    private static class ConfigSlider extends SliderWidget {
        private final String label; private final int min,max; private final IntConsumer setter;
        ConfigSlider(int x,int y,int w,String label,int min,int max,int current,IntConsumer setter){
            super(x,y,w,20,Text.empty(),(current-min)/(double)(max-min));this.label=label;this.min=min;this.max=max;this.setter=setter;updateMessage();
        }
        private int intValue(){return min+(int)Math.round(value*(max-min));}
        @Override protected void updateMessage(){setMessage(Text.literal(label+": "+intValue()));}
        @Override protected void applyValue(){setter.accept(intValue());}
    }
}