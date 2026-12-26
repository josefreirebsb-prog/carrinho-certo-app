# Gera a MESMA chave de assinatura a partir da senha secreta (segredo do Actions).
# A chave nunca fica no repositório: só a senha, como segredo.
import os, hashlib, datetime, sys
from cryptography import x509
from cryptography.x509.oid import NameOID
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import rsa
from cryptography.hazmat.primitives.serialization import pkcs12

senha = os.environ["KEYSTORE_PASSWORD"]
saida = sys.argv[1]

class DRBG:
    def __init__(self, seed): self.seed = seed; self.cont = 0; self.buf = b""
    def bytes(self, n):
        while len(self.buf) < n:
            self.buf += hashlib.sha512(self.seed + self.cont.to_bytes(8, "big")).digest()
            self.cont += 1
        r, self.buf = self.buf[:n], self.buf[n:]
        return r
    def int_bits(self, bits):
        v = int.from_bytes(self.bytes(bits // 8), "big")
        v |= (1 << (bits - 1)) | (1 << (bits - 2)) | 1
        return v

def eh_primo(n, drbg, rodadas=40):
    if n < 2: return False
    for p in [2,3,5,7,11,13,17,19,23,29,31,37]:
        if n % p == 0: return n == p
    d, r = n - 1, 0
    while d % 2 == 0: d //= 2; r += 1
    for _ in range(rodadas):
        a = 2 + int.from_bytes(drbg.bytes(16), "big") % (n - 3)
        x = pow(a, d, n)
        if x in (1, n - 1): continue
        for _ in range(r - 1):
            x = x * x % n
            if x == n - 1: break
        else: return False
    return True

def primo(drbg, bits=1024):
    while True:
        c = drbg.int_bits(bits)
        while not eh_primo(c, drbg): c += 2
        if c.bit_length() == bits: return c

drbg = DRBG(hashlib.sha256(("carrinho-certo:" + senha).encode()).digest())
p, q = primo(drbg), primo(drbg)
if p == q: q = primo(drbg)
e = 65537
phi = (p - 1) * (q - 1)
d = pow(e, -1, phi)
key = rsa.RSAPrivateNumbers(p, q, d, d % (p - 1), d % (q - 1), pow(q, -1, p),
        rsa.RSAPublicNumbers(e, p * q)).private_key()
nome = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, "Carrinho Certo"),
                  x509.NameAttribute(NameOID.ORGANIZATION_NAME, "Jose Freire"),
                  x509.NameAttribute(NameOID.COUNTRY_NAME, "BR")])
cert = (x509.CertificateBuilder().subject_name(nome).issuer_name(nome)
        .public_key(key.public_key()).serial_number(20261226)
        .not_valid_before(datetime.datetime(2026, 1, 1, tzinfo=datetime.timezone.utc))
        .not_valid_after(datetime.datetime(2056, 1, 1, tzinfo=datetime.timezone.utc))
        .sign(key, hashes.SHA256()))
dados = pkcs12.serialize_key_and_certificates(
    b"carrinho-certo", key, cert, None,
    serialization.BestAvailableEncryption(senha.encode()))
open(saida, "wb").write(dados)
print("chave gerada:", len(dados), "bytes")
