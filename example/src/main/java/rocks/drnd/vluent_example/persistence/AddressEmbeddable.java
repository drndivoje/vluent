package rocks.drnd.vluent_example.persistence;

import jakarta.persistence.Embeddable;
import rocks.drnd.vluent_example.dto.Address;

@Embeddable
public record AddressEmbeddable(String street, String city, String zipCode, String country) {

  public static AddressEmbeddable from(Address address) {
    return new AddressEmbeddable(
        address.street(), address.city(), address.zipCode(), address.country());
  }

  public Address toAddress() {
    return new Address(street, city, zipCode, country);
  }
}
