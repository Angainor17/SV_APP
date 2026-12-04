package org.amse.ys.zip

import java.io.IOException

class ZipException constructor(
    message: String? = null
) : IOException(message)
