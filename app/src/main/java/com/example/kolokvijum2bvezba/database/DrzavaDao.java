package com.example.kolokvijum2bvezba.database;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.kolokvijum2bvezba.model.Drzava;

import java.util.List;

@Dao
public interface DrzavaDao {

    @Insert
    void insertAll(List<Drzava> drzave);

    @Query("SELECT * FROM drzave ORDER BY id DESC LIMIT 1")
    Drzava getLast();

    @Query("SELECT * FROM drzave ORDER BY id ASC LIMIT 1")
    Drzava getFirst();

    @Query("DELETE FROM drzave WHERE id = :id")
    void deleteById(int id);

    @Query("SELECT COUNT(*) FROM drzave")
    int getCount();

    @Query("DELETE FROM drzave")
    void deleteAll();
}
