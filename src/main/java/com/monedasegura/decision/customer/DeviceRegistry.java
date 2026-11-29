package com.monedasegura.decision.customer;

import java.time.Instant;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Finds a device by fingerprint and registers it the first time it is seen. The insert commits on its own,
 * before the transaction that uses it.
 */
@Component
public class DeviceRegistry {

	private final DeviceRepository devices;

	public DeviceRegistry(DeviceRepository devices) {
		this.devices = devices;
	}

	public Device resolve(String fingerprint, DeviceOs os, Instant firstSeenAt) {
		return devices.findByFingerprint(fingerprint).orElseGet(() -> register(fingerprint, os, firstSeenAt));
	}

	private Device register(String fingerprint, DeviceOs os, Instant firstSeenAt) {
		Device device = new Device();
		device.setFingerprint(fingerprint);
		device.setOs(os);
		device.setFirstSeenAt(firstSeenAt);
		try {
			return devices.saveAndFlush(device);
		}
		catch (DataIntegrityViolationException ex) {
			// Another request registered the same fingerprint first.
			return devices.findByFingerprint(fingerprint).orElseThrow(() -> ex);
		}
	}

}
