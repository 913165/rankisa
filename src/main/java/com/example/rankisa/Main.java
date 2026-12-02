package com.example.rankisa;

import java.util.TimeZone;

public class Main {
    public static void main(String[] args) {
        System.out.println("Timezone: " +
            TimeZone.getDefault().getID());

        System.out.println("Property: " +
            System.getProperty("user.timezone"));
    }
}