package com.gtnhplanner.compat.mc;

import java.io.IOException;
import java.io.InputStream;

public interface IResource {

    InputStream getInputStream() throws IOException;
}
