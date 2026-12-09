#!/usr/bin/env python3
"""Read classic pcap IP endpoints for P5 without guessing process ownership.

Packet captures have no Android UID metadata. This reader reports endpoints only; absence of a matching
proxy entry does not imply OS ownership. Unsupported or truncated captures fail closed.
"""
from __future__ import annotations

import ipaddress
import struct
from dataclasses import dataclass
from pathlib import Path

MAGIC = {
    b"\xd4\xc3\xb2\xa1": ("<", 1_000_000),
    b"\xa1\xb2\xc3\xd4": (">", 1_000_000),
    b"\x4d\x3c\xb2\xa1": ("<", 1_000_000_000),
    b"\xa1\xb2\x3c\x4d": (">", 1_000_000_000),
}


@dataclass(frozen=True, order=True)
class Endpoint:
    source: str
    destination: str
    protocol: int
    port: int | None


def ip_payload(frame: bytes, linktype: int) -> bytes | None:
    if linktype == 1:  # Ethernet, optionally 802.1Q VLAN tagged
        if len(frame) < 14:
            raise ValueError("truncated Ethernet frame")
        kind, offset = struct.unpack_from("!H", frame, 12)[0], 14
        while kind in (0x8100, 0x88A8):
            if len(frame) < offset + 4:
                raise ValueError("truncated VLAN header")
            kind, offset = struct.unpack_from("!H", frame, offset + 2)[0], offset + 4
        return frame[offset:] if kind in (0x0800, 0x86DD) else None
    if linktype in (101, 228, 229):  # raw IPv4/IPv6
        return frame
    if linktype in (113, 276):  # Linux cooked capture v1 or v2
        offset = 16 if linktype == 113 else 20
        if len(frame) < offset:
            raise ValueError("truncated cooked header")
        kind = struct.unpack_from("!H", frame, 14 if linktype == 113 else 0)[0]
        return frame[offset:] if kind in (0x0800, 0x86DD) else None
    raise ValueError(f"unsupported pcap link type {linktype}")


def endpoint(packet: bytes) -> Endpoint:
    if not packet:
        raise ValueError("empty IP packet")
    version = packet[0] >> 4
    if version == 4:
        if len(packet) < 20:
            raise ValueError("truncated IPv4 header")
        offset = (packet[0] & 15) * 4
        if offset < 20 or len(packet) < offset:
            raise ValueError("invalid IPv4 header length")
        source = str(ipaddress.ip_address(packet[12:16]))
        target = str(ipaddress.ip_address(packet[16:20]))
        protocol = packet[9]
        fragmented = bool(struct.unpack_from("!H", packet, 6)[0] & 0x1FFF)
    elif version == 6:
        if len(packet) < 40:
            raise ValueError("truncated IPv6 header")
        source = str(ipaddress.ip_address(packet[8:24]))
        target = str(ipaddress.ip_address(packet[24:40]))
        protocol, offset, fragmented = packet[6], 40, False
        # Do not pretend an unparsed extension is TCP/UDP or silently drop it.
        if protocol in (0, 43, 44, 50, 51, 60):
            return Endpoint(source, target, protocol, None)
    else:
        raise ValueError(f"unexpected IP version {version}")
    port = None
    if protocol in (6, 17) and not fragmented:
        if len(packet) < offset + 4:
            raise ValueError("truncated transport header")
        port = struct.unpack_from("!H", packet, offset + 2)[0]
    return Endpoint(source, target, protocol, port)


def read_pcap(path: Path, start: float, end: float) -> set[Endpoint]:
    data = path.read_bytes()
    if len(data) < 24 or data[:4] not in MAGIC:
        raise ValueError("invalid or unsupported pcap header")
    endian, fraction = MAGIC[data[:4]]
    linktype = struct.unpack_from(endian + "I", data, 20)[0]
    if linktype not in (1, 101, 113, 228, 229, 276) or end < start:
        raise ValueError("unsupported link type or invalid capture interval")
    offset, found = 24, set()
    while offset < len(data):
        if offset + 16 > len(data):
            raise ValueError("truncated pcap record header")
        seconds, subsecond, captured, original = struct.unpack_from(endian + "IIII", data, offset)
        offset += 16
        if captured != original or offset + captured > len(data):
            raise ValueError("truncated or malformed pcap record")
        frame = data[offset:offset + captured]
        offset += captured
        timestamp = seconds + subsecond / fraction
        if start <= timestamp <= end:
            payload = ip_payload(frame, linktype)
            if payload is not None:
                found.add(endpoint(payload))
    return found
