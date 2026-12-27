package com.bleudev.modsync.client

// http
class ServerErrorException(val code: Int, message: String) : Exception(message)
