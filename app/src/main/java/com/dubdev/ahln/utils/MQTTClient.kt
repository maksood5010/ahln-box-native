package com.dubdev.ahln.utils

import android.content.Context
import android.util.Log
import com.dubdev.ahln.R
import info.mqtt.android.service.Ack
import info.mqtt.android.service.MqttAndroidClient
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo
import org.bouncycastle.openssl.PEMKeyPair
import org.bouncycastle.openssl.PEMParser
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttException
import org.eclipse.paho.client.mqttv3.MqttMessage
import java.io.InputStream
import java.io.InputStreamReader
import java.security.KeyFactory
import java.security.KeyStore
import java.security.SecureRandom
import java.security.Security
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory


class MQTTClient(
    val context: Context,
    serverURI: String,
    clientID: String = "",
) {
    private var mqttClient = MqttAndroidClient(context!!, serverURI, clientID, Ack.AUTO_ACK)
    private val defaultCbConnect = object : IMqttActionListener {
        override fun onSuccess(asyncActionToken: IMqttToken?) {
            Log.d(this.javaClass.name, "(Default) Connection success")
        }

        override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
            Log.d(this.javaClass.name, "Connection failed: ${exception.toString()}")
        }
    }
    private val defaultCbClient = object : MqttCallback {
        override fun messageArrived(topic: String?, message: MqttMessage?) {
            Log.d(this.javaClass.name, "Receive message: ${message.toString()} from topic: $topic")
        }

        override fun connectionLost(cause: Throwable?) {
            Log.d(this.javaClass.name, "Connection lost ${cause.toString()}")
        }

        override fun deliveryComplete(token: IMqttDeliveryToken?) {
            Log.d(this.javaClass.name, "Delivery completed")
        }
    }
    private val defaultCbSubscribe = object : IMqttActionListener {
        override fun onSuccess(asyncActionToken: IMqttToken?) {
            Log.d(this.javaClass.name, "Subscribed to topic")
        }

        override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
            Log.d(this.javaClass.name, "Failed to subscribe topic")
        }
    }
    private val defaultCbUnsubscribe = object : IMqttActionListener {
        override fun onSuccess(asyncActionToken: IMqttToken?) {
            Log.d(this.javaClass.name, "Unsubscribed to topic")
        }

        override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
            Log.d(this.javaClass.name, "Failed to unsubscribe topic")
        }
    }
    private val defaultCbPublish = object : IMqttActionListener {
        override fun onSuccess(asyncActionToken: IMqttToken?) {
            Log.d(this.javaClass.name, "Message published to topic")
        }

        override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
            Log.d(this.javaClass.name, "Failed to publish message to topic")
        }
    }
    private val defaultCbDisconnect = object : IMqttActionListener {
        override fun onSuccess(asyncActionToken: IMqttToken?) {
            Log.d(this.javaClass.name, "Disconnected")
        }

        override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
            Log.d(this.javaClass.name, "Failed to disconnect")
        }
    }

    fun connect(
        username: String = "",
        password: String = "",
        cbConnect: IMqttActionListener = defaultCbConnect,
        cbClient: MqttCallback = defaultCbClient,
        keepAliveInterval: Int = 60,
    ) {
        mqttClient.setCallback(cbClient)

        val options = MqttConnectOptions()
        /*try {
//            val caCrtFile: InputStream = context.resources.openRawResource(R.raw.amazon_root_ca)
//            val crtFile: InputStream = context.resources.openRawResource(R.raw.mqtt_certificate)
//            val keyFile: InputStream = context.resources.openRawResource(R.raw.mqtt_private)
            options.socketFactory = getSocketFactory(context)
        } catch (e: java.lang.Exception) {
            e.printStackTrace()
        }*/
        options.userName = username
        options.password = password.toCharArray()
        options.isCleanSession = false
//        options.socketFactory = getSocketFactoryFromCerts(
//            context,
//            caInput = context.assets.open("ahln_android.cert.pem"),
//            crtInput = context.assets.open("root_ca.crt"),
//            keyInput = context.assets.open("ahln_android_private.key")
//        )
        options.isAutomaticReconnect = true

        options.keepAliveInterval = keepAliveInterval

//        options.mqttVersion = MqttConnectOptions.MQTT_VERSION_3_1_1

        try {
            val connect = mqttClient.connect(options, null, cbConnect)
        } catch (e: MqttException) {
            e.printStackTrace()
        }
    }

    fun isConnected(): Boolean {
        return mqttClient.isConnected
    }

    fun reconnect() {
        if(!mqttClient.isConnected) {
            mqttClient.reconnect()
        }
    }

    fun subscribe(
        topic: String,
        qos: Int = 1,
        cbSubscribe: IMqttActionListener = defaultCbSubscribe,
    ) {
        try {
            mqttClient.subscribe(topic, qos, null, cbSubscribe)
        } catch (e: MqttException) {
            e.printStackTrace()
        }
    }

    fun subscribes(
        topic: Array<String>,
        qos: IntArray,
        cbSubscribe: IMqttActionListener = defaultCbSubscribe,
    ) {
        try {
            mqttClient.subscribe(topic, qos, null, cbSubscribe)
        } catch (e: MqttException) {
            e.printStackTrace()
        }
    }

    fun unsubscribe(
        topic: String,
        cbUnsubscribe: IMqttActionListener = defaultCbUnsubscribe,
    ) {
        try {
            mqttClient.unsubscribe(topic, null, cbUnsubscribe)
        } catch (e: MqttException) {
            e.printStackTrace()
        }
    }

    fun publish(
        topic: String,
        msg: String,
        qos: Int = 1,
        retained: Boolean = false,
        cbPublish: IMqttActionListener = defaultCbPublish,
    ) {
        try {
            val message = MqttMessage()
            message.payload = msg.toByteArray()
            message.qos = qos
            message.isRetained = retained
            mqttClient.publish(topic, message, null, cbPublish)
        } catch (e: MqttException) {
            e.printStackTrace()
        }
    }

    fun disconnect(cbDisconnect: IMqttActionListener = defaultCbDisconnect) {
        try {
            mqttClient.disconnect(null, cbDisconnect)
        } catch (e: MqttException) {
            e.printStackTrace()
        }
    }

    /*fun getSocketFactoryFromCerts(
        context: Context,
        caInput: InputStream,
        crtInput: InputStream,
        keyInput: InputStream,
    ): SSLSocketFactory {
        Security.addProvider(org.bouncycastle.jce.provider.BouncyCastleProvider())

        val cf = CertificateFactory.getInstance("X.509")
        val caCert = cf.generateCertificate(caInput)

        val cert = cf.generateCertificate(crtInput)

        val keyFactory = KeyFactory.getInstance("RSA")
        val keyBytes = keyInput.readBytes()
        val privateKeySpec = PKCS8EncodedKeySpec(keyBytes)
        Log.d("TAG", "getSocketFactoryFromCerts: ahln-android-private-pkcs8.key")
        val privateKey = keyFactory.generatePrivate(privateKeySpec)

        val ks = KeyStore.getInstance(KeyStore.getDefaultType())
        ks.load(null, null)
        ks.setCertificateEntry("ca", caCert)
        ks.setCertificateEntry("cert", cert)
        ks.setKeyEntry("key", privateKey, "".toCharArray(), arrayOf(cert))

        val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        tmf.init(ks)

        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        kmf.init(ks, "".toCharArray())

        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(kmf.keyManagers, tmf.trustManagers, null)

        return sslContext.socketFactory
    }*/
/*
    fun getSocketFactory(context: Context): SSLSocketFactory {
        Security.addProvider(org.bouncycastle.jce.provider.BouncyCastleProvider())

        val caCertInput = context.resources.openRawResource(R.raw.amazon_root_ca)
        val clientCertInput = context.resources.openRawResource(R.raw.mqtt_certificate)
        val privateKeyInput = context.resources.openRawResource(R.raw.mqtt_private)

        val certFactory = CertificateFactory.getInstance("X.509")
        val caCert = certFactory.generateCertificate(caCertInput)
        val clientCert = certFactory.generateCertificate(clientCertInput)

        val parser = PEMParser(InputStreamReader(privateKeyInput))
        val keyObject = parser.readObject()

        val converter = JcaPEMKeyConverter()
        val privateKey = when (keyObject) {
            is PEMKeyPair -> converter.getKeyPair(keyObject).private
            is PrivateKeyInfo -> converter.getPrivateKey(keyObject)
            else -> throw IllegalArgumentException("Unsupported key format")
        }

        // Create a KeyStore for the client certificate and private key
        val keyStore = KeyStore.getInstance(KeyStore.getDefaultType())
        keyStore.load(null, null)
        keyStore.setCertificateEntry("cert-alias", clientCert)
        keyStore.setKeyEntry("key-alias", privateKey, "".toCharArray(), arrayOf(clientCert))

        val keyManagerFactory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        keyManagerFactory.init(keyStore, "".toCharArray())

        // Trust store for the CA cert
        val trustStore = KeyStore.getInstance(KeyStore.getDefaultType())
        trustStore.load(null, null)
        trustStore.setCertificateEntry("ca", caCert)

        val trustManagerFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        trustManagerFactory.init(trustStore)

        val sslContext = SSLContext.getInstance("TLSv1.2")
        sslContext.init(keyManagerFactory.keyManagers, trustManagerFactory.trustManagers, SecureRandom())
        return sslContext.socketFactory
    }*/


    /*@Throws(Exception::class)
    fun getSocketFactory(
        caCrtFile: InputStream, crtFile: InputStream, keyFile: InputStream,
        password: String,
    ): SSLSocketFactory {
        Security.addProvider(BouncyCastleProvider())

        // load CA certificate
        var caCert: X509Certificate? = null

        var bis = BufferedInputStream(caCrtFile)
        val cf: CertificateFactory = CertificateFactory.getInstance("X.509")

        while (bis.available() > 0) {
            caCert = cf.generateCertificate(bis) as X509Certificate
        }

        // load client certificate
        bis = BufferedInputStream(crtFile)
        var cert: X509Certificate? = null
        while (bis.available() > 0) {
            cert = cf.generateCertificate(bis) as X509Certificate
        }

        // load client private cert
        val pemParser = PEMParser(InputStreamReader(keyFile))
        val `object` = pemParser.readObject()
        val converter = JcaPEMKeyConverter().setProvider("BC")
        val key = converter.getKeyPair(`object` as PEMKeyPair)

        val caKs = KeyStore.getInstance(KeyStore.getDefaultType())
        caKs.load(null, null)
        caKs.setCertificateEntry("cert-certificate", caCert)
        val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        tmf.init(caKs)

        val ks = KeyStore.getInstance(KeyStore.getDefaultType())
        ks.load(null, null)
        ks.setCertificateEntry("certificate", cert)
        ks.setKeyEntry(
            "private-cert", key.private, password.toCharArray(), arrayOf(cert)
        )
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        kmf.init(ks, password.toCharArray())

        val context = SSLContext.getInstance("TLSv1.2")
        context.init(kmf.keyManagers, tmf.trustManagers, null)

        return context.socketFactory
    }*/

}