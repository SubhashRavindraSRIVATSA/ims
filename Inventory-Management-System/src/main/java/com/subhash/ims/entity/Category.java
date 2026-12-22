package com.subhash.ims.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Entity
@Table(name = "categories")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Category name is required")
    @Size(max = 100, message = "Category name must be at most 100 characters")
    @Column(nullable = false, unique = true)
    private String name;

    /** Key of the icon shown in the UI (e.g. "dairy"); optional, the UI falls back to a default. */
    @Size(max = 50, message = "Icon key must be at most 50 characters")
    @Column(length = 50)
    private String icon;

    /** Parent category when this is a sub-category (one level only); null for top-level categories. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "parent_id")
    private Category parent;
}
