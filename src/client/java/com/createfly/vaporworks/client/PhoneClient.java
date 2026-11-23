package com.createfly.vaporworks.client;

import com.createfly.vaporworks.PhonePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class PhoneClient {
    public static volatile boolean capture;
    public static volatile boolean callMicrophoneMuted;
    public static PhoneCommsState comms=new PhoneCommsState();
    public static final class PhoneCommsState {
        public com.createfly.vaporworks.PhoneComms.State state=new com.createfly.vaporworks.PhoneComms.State("idle","","",false,false,0,"");
    }
    public static void init() {
        PhoneNetwork.receive(PhonePayload.Cards.TYPE,(payload,context)->context.client().execute(()->{
            if(context.client().gui.screen() instanceof PhoneScreen phone)phone.acceptCards(payload.state());
        }));
        PhoneNetwork.receive(PhonePayload.Navigation.TYPE,(payload,context)->context.client().execute(()->{
            if(context.client().gui.screen() instanceof PhoneScreen phone)phone.acceptNavigation(payload.data());
        }));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{PhoneDiscUpload.reset();PhoneRoundClient.reset();capture=false;callMicrophoneMuted=false;comms=new PhoneCommsState();PhoneAlertAudio.clear(c);});
        PhoneNetwork.receive(PhonePayload.Round.DOWN,(payload,context)->context.client().execute(()->PhoneRoundClient.receive(payload)));
        PhoneNetwork.receive(PhonePayload.DiscProgress.TYPE,(payload,context)->context.client().execute(()->{
            PhoneDiscUpload.receive(payload);
            if(context.client().gui.screen() instanceof PhoneScreen phone)phone.uploadChanged();
        }));
        PhoneNetwork.receive(PhonePayload.Alert.TYPE,(payload,context)->context.client().execute(()->PhoneAlertAudio.receive(context.client(),payload)));
        PhoneNetwork.receive(PhonePayload.Comms.TYPE,(payload,context)->context.client().execute(()->{
            if(payload.state().phase().equals("idle"))callMicrophoneMuted=false;
            comms.state=payload.state();
            if(!comms.state.phase().equals("idle"))PhoneRoundClient.stop();
            capture=context.client().gui.screen() instanceof PhoneScreen && (PhoneRoundClient.recording||comms.state.recording()||(comms.state.phase().equals("active")&&!callMicrophoneMuted));
            if(context.client().gui.screen() instanceof PhoneScreen phone)phone.acceptComms(payload.state());
        }));
        PhoneNetwork.receive(PhonePayload.Spy.TYPE,(payload,context)->context.client().execute(()->{if(context.client().gui.screen() instanceof PhoneScreen phone)phone.acceptSpy(payload.state());}));
        PhoneNetwork.receive(PhonePayload.History.TYPE,(payload,context)->context.client().execute(()->{if(context.client().gui.screen() instanceof PhoneScreen phone)phone.acceptHistory(payload);}));
        PhoneNetwork.receive(PhonePayload.State.TYPE, (payload,context) -> context.client().execute(() -> {
            if (payload.snapshot().open()) context.client().gui.setScreen(new PhoneScreen(payload.snapshot()));
            else if(context.client().gui.screen() instanceof PhoneScreen phone) phone.accept(payload.snapshot());
        }));
    }
    private PhoneClient() {}
}
