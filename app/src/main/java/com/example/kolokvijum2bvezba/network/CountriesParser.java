package com.example.kolokvijum2bvezba.network;

import com.example.kolokvijum2bvezba.model.Drzava;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.List;

public class CountriesParser {

    public static List<Drzava> parse(String rawJson) {
        String fixed = rawJson
                .replaceAll("([{,]\\s*)(\\w+)(\\s*:)", "$1\"$2\"$3")
                .replace("'", "\"");

        Gson gson = new Gson();
        Type type = new TypeToken<List<Drzava>>() {}.getType();
        return gson.fromJson(fixed, type);
    }
}
