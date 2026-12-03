package fr.capitaine_max.baritoneweb;

import io.nayuki.qrcodegen.QrCode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PhoneAccessTest {
	@Test
	void adresseWifiPrefereeEnPremier() {
		assertEquals(List.of("192.168.1.20", "10.0.0.5", "172.20.1.1", "172.40.0.1"),
				PhoneAccess.lanAddresses(List.of("172.40.0.1", "10.0.0.5", "169.254.3.4", "192.168.1.20", "172.20.1.1", "127.0.0.1")));
		assertTrue(PhoneAccess.lanAddresses(List.of("169.254.1.1")).isEmpty());
	}

	@Test
	void urlAvecCode() {
		assertEquals("http://192.168.1.20:8765/?t=abc", PhoneAccess.url("192.168.1.20", 8765, "abc"));
	}

	@Test
	void qrCodeDeLaPage() {
		String url = PhoneAccess.url("192.168.100.200", 8765, new AccessToken().value());
		QrCode qr = QrCode.encodeText(url, QrCode.Ecc.LOW);
		// Niveau LOW (écran : pas de dégâts possibles) -> version 4 = 33 modules, gros carrés faciles à scanner
		assertTrue(qr.size <= 33, "QR code trop grand : " + qr.size);
	}
}
