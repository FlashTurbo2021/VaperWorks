package com.createfly.vaporworks.client;

import com.createfly.vaporworks.client.LandlineControls.Contact;
import com.createfly.vaporworks.clientonly.CallCompatibility;
import com.createfly.vaporworks.clientonly.RelayClient;
import com.createfly.vaporworks.clientonly.VoiceBridgeCalls;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class LandlineNumberBook implements LandlineControls.NumberBook {
    private JsonArray lastUsers;
    private JsonObject lastDirectory;
    private List<Contact> contacts = List.of();
    private List<CallCompatibility.FoxContact> lastFoxContacts = List.of();
    private boolean foxSelected;

    private static boolean fox() {
        return CallCompatibility.selected().equals("fox");
    }

    @Override
    public String provider() {
        return fox() ? "Номер Fox Mobile" : "Номер VaperWorks";
    }

    @Override
    public List<Contact> contacts() {
        boolean useFox = fox();
        if (useFox) {
            var saved = CallCompatibility.foxContacts();
            if (!foxSelected || !saved.equals(lastFoxContacts)) {
                lastFoxContacts = saved;
                contacts = saved.stream().map(contact -> new Contact("", contact.name(), contact.number()))
                        .sorted(Comparator.comparing(Contact::name, String.CASE_INSENSITIVE_ORDER)).toList();
            }
            foxSelected = true;
            return contacts;
        }
        var users = RelayClient.list("users");
        var directory = RelayClient.phoneDirectory();
        if (foxSelected || !users.equals(lastUsers) || !directory.equals(lastDirectory)) {
            foxSelected = false;
            lastUsers = users;
            lastDirectory = directory;
            var merged = new LinkedHashMap<String, Contact>();
            var numbers = directory.getAsJsonObject("contactNumbers");
            for (var entry : users) {
                var user = entry.getAsJsonObject();
                String account = user.get("account").getAsString();
                if (account.equals(RelayClient.account)) continue;
                String number = numbers != null && numbers.has(account) ? numbers.get(account).getAsString() : "";
                merged.put(account, new Contact(account, user.get("nick").getAsString(), number));
            }
            if (directory.has("savedContacts")) {
                for (var entry : directory.getAsJsonArray("savedContacts")) {
                    var saved = entry.getAsJsonObject();
                    String account = saved.get("account").getAsString();
                    if (account.equals(RelayClient.account) || numbers == null || !numbers.has(account)) continue;
                    merged.putIfAbsent(account, new Contact("", saved.get("nick").getAsString(),
                            numbers.get(account).getAsString()));
                }
            }
            contacts = merged.values().stream().sorted(Comparator.comparing(Contact::name,
                    String.CASE_INSENSITIVE_ORDER)).toList();
        }
        return contacts;
    }

    @Override
    public void dial(String number, BooleanSupplier ready, Consumer<String> done) {
        if (fox()) CallCompatibility.dialFoxNumber(number, number, ready, done);
        else done.accept(VoiceBridgeCalls.dialNumber(number));
    }

    @Override
    public void call(Contact contact, BooleanSupplier ready, Consumer<String> done) {
        if (fox()) {
            CallCompatibility.dialFoxNumber(contact.number(), contact.name(), ready, done);
        } else if (!contact.number().isBlank()) {
            dial(contact.number(), ready, done);
        } else {
            VoiceBridgeCalls.call(contact.account());
            done.accept(VoiceBridgeCalls.idle() ? RelayClient.displayStatus() : "");
        }
    }
}
