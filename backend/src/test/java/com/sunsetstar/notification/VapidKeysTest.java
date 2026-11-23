package com.sunsetstar.notification;

import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * VAPID 키 글자 ↔ 열쇠 변환과 서버 시작 때 검사 테스트.
 */
class VapidKeysTest {

    private static KeyPair newPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(P256.params());
        return generator.generateKeyPair();
    }

    private static VapidProperties properties(KeyPair publicFrom, KeyPair privateFrom) {
        return new VapidProperties(
                P256.encode(P256.toBytes((ECPublicKey) publicFrom.getPublic())),
                P256.encode(P256.toBytes((ECPrivateKey) privateFrom.getPrivate())),
                "mailto:test@example.com");
    }

    @Test
    void 공개키는_65바이트_비밀키는_32바이트_글자가_된다() throws Exception {
        KeyPair pair = newPair();

        byte[] publicBytes = P256.toBytes((ECPublicKey) pair.getPublic());
        byte[] privateBytes = P256.toBytes((ECPrivateKey) pair.getPrivate());

        assertThat(publicBytes).hasSize(65);
        assertThat(publicBytes[0]).isEqualTo((byte) 0x04);
        assertThat(privateBytes).hasSize(32);
        assertThat(P256.encode(publicBytes)).doesNotContain("+", "/", "=");
    }

    @Test
    void 글자로_바꿨다가_다시_열쇠로_바꿔도_같다() throws Exception {
        KeyPair pair = newPair();

        VapidKeys keys = new VapidKeys(properties(pair, pair));

        assertThat(keys.publicKey().getW()).isEqualTo(((ECPublicKey) pair.getPublic()).getW());
        assertThat(keys.privateKey().getS()).isEqualTo(((ECPrivateKey) pair.getPrivate()).getS());
        assertThat(keys.publicKeyText()).isEqualTo(P256.encode(P256.toBytes((ECPublicKey) pair.getPublic())));
    }

    @Test
    void 짝이_아닌_두_키를_넣으면_서버가_켜지지_않는다() throws Exception {
        assertThatThrownBy(() -> new VapidKeys(properties(newPair(), newPair())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("짝이 맞지 않아요");
    }

    @Test
    void 형식이_틀린_글자를_넣으면_서버가_켜지지_않는다() {
        VapidProperties wrong = new VapidProperties("여기에_VAPID_공개키", "abc", "mailto:test@example.com");

        assertThatThrownBy(() -> new VapidKeys(wrong))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("형식이 올바르지 않아요");
    }
}
