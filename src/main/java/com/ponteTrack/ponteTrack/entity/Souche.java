package com.ponteTrack.ponteTrack.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "souches", uniqueConstraints = {
        @UniqueConstraint(name = "uk_souches_nom", columnNames = "nom")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Souche {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(length = 500)
    private String description;

    @OneToMany(mappedBy = "souche", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<NormePonte> normes = new ArrayList<>();
}

