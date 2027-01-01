package com.ios.safari.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignInHandOffTest {
    @Test
    fun signInStartsAreRecognised() {
        listOf(
            "https://accounts.google.com/o/oauth2/v2/auth?client_id=a&redirect_uri=com.app%3A%2Fcb&response_type=code",
            "https://accounts.google.com/o/oauth2/auth?client_id=a",
            "https://accounts.google.com/signin/oauth?client_id=a",
            "https://shop.auth.ap-south-1.amazoncognito.com/oauth2/authorize?identity_provider=Google&response_type=code&client_id=a&redirect_uri=app://cb",
            "https://project.firebaseapp.com/__/auth/handler?providerId=google.com"
        ).forEach { assertTrue(it, SignInHandOff.isSignIn(it)) }
    }

    @Test
    fun ordinaryLinksStayInSafari() {
        listOf(
            "https://accounts.google.com/",
            "https://www.google.com/search?q=oauth2",
            "https://example.com/?client_id=a",
            "https://example.com/page#client_id=a&redirect_uri=b&response_type=c",
            "http://example.com/authorize?client_id=a&redirect_uri=b&response_type=c"
        ).forEach { assertFalse(it, SignInHandOff.isSignIn(it)) }
    }
}
