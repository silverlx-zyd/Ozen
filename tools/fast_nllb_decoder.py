#!/usr/bin/env python3
"""Makes the Xenova NLLB-200 int8 merged decoder cheap enough for a phone.

The exported graph stores the shared embedding as int8, but its output projection (`/lm_head/MatMul`) first
dequantizes the whole 256206x1024 matrix to float32 (1 GB) on every generated token. That alone is ~200 ms
per token on a PC and a gigabyte of temporary memory on a phone.

This script swaps `DequantizeLinear -> MatMul` for the same product done in int8
(`DynamicQuantizeLinear -> MatMulInteger -> Cast -> Mul`), exactly how the rest of the model's matrices run.
Usage: fast_nllb_decoder.py decoder_model_merged_quantized.onnx out.onnx
"""
import sys

import onnx
from onnx import TensorProto, helper


def patch(graph: onnx.GraphProto) -> int:
    patched = 0
    nodes = list(graph.node)
    for idx, node in enumerate(nodes):
        if node.op_type != "MatMul" or node.name != "/lm_head/MatMul":
            continue
        hidden, weight_f = node.input
        dq = next(n for n in nodes if weight_f in n.output)
        assert dq.op_type == "DequantizeLinear", dq.op_type
        w_q, w_scale, w_zp = dq.input
        p = "lm_head_int8/"
        new = [
            helper.make_node("DynamicQuantizeLinear", [hidden], [p + "hq", p + "hscale", p + "hzp"], name=p + "dql"),
            helper.make_node("MatMulInteger", [p + "hq", w_q, p + "hzp", w_zp], [p + "acc"], name=p + "mmi"),
            helper.make_node("Cast", [p + "acc"], [p + "accf"], name=p + "cast", to=TensorProto.FLOAT),
            helper.make_node("Mul", [p + "hscale", w_scale], [p + "scale"], name=p + "scale"),
            helper.make_node("Mul", [p + "accf", p + "scale"], list(node.output), name=p + "mul"),
        ]
        nodes[idx:idx + 1] = new
        nodes.remove(dq)
        patched += 1
        break
    del graph.node[:]
    graph.node.extend(nodes)
    return patched


def main(src: str, dst: str) -> None:
    model = onnx.load(src)
    total = 0
    for node in model.graph.node:
        if node.op_type == "If":
            for attr in node.attribute:
                if attr.type == onnx.AttributeProto.GRAPH:
                    total += patch(attr.g)
    assert total == 2, f"expected the two If branches to be patched, got {total}"
    onnx.checker.check_model(model)
    onnx.save(model, dst)
    print(f"patched {total} lm_head projections -> {dst}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
