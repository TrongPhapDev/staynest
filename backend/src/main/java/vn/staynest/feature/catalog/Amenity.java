package vn.staynest.feature.catalog;

import jakarta.persistence.*;

@Entity
@Table(name = "amenities")
public class Amenity {
    @Id
    @Column(length = 40)
    private String code;

    @Column(nullable = false, length = 100)
    private String label;

    @Column(nullable = false, length = 40)
    private String category;

    protected Amenity() {}

    public Amenity(String code, String label, String category) {
        this.code = code;
        this.label = label;
        this.category = category;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public String getCategory() {
        return category;
    }
}
