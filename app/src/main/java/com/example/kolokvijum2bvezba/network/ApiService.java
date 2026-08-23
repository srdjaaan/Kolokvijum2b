package com.example.kolokvijum2bvezba.network;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.GET;

public interface ApiService {

    @GET("countries")
    Call<ResponseBody> getCountries();
}
