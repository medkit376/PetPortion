package com.example.petportion;

final class PetProfile {
    static final String ID = "petProfileId";
    static final String CREATE = "createPetProfile";

    final long id;
    final String name;
    final Pet pet;
    final String breed;
    final String brand;
    final byte[] photo;

    PetProfile(long id, String name, Pet pet, String breed, String brand, byte[] photo) {
        this.id = id;
        this.name = name;
        this.pet = pet;
        this.breed = breed;
        this.brand = brand;
        this.photo = photo;
    }
}
