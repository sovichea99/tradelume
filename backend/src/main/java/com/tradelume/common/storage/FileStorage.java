package com.tradelume.common.storage;

import java.util.Optional;

/** Private files. Callers check who may see a file; the storage does not know users. */
public interface FileStorage {

	void store(String key, byte[] content);

	Optional<byte[]> load(String key);

	/** Does nothing if there is no such file. */
	void delete(String key);

}
