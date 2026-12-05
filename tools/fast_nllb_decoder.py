#!/usr/bin/env python3
"""Makes the Xenova NLLB-200 int8 merged decoder cheap enough for a phone.

The exported graph stores the shared embedding as int8, but its output projection (`/lm_head/MatMul`) first
dequantizes the whole 256206x1024 matrix to float32 (1 GB) on every generated token. That alone is ~200 ms
per token on a PC and a gigabyte of temporary memory on a phone.

This script swaps `DequantizeLinear -> MatMul` for the same product done in int8
(`DynamicQuantizeLinear -> MatMulInteger -> Cast -> Mul`), exactly how the rest of the model's matrices run.

The graph also holds a `Transpose` of that 262 MB matrix in each of its two branches, which ONNX Runtime folds
into two extra copies at load time (+524 MB, slow start). The product is therefore written the other way round,
(W x h^T)^T, with W in its original [vocab, 1024] layout, so no transposed copy exists at all.
Usage: fast_nllb_decoder.py decoder_model_merged_quantized.onnx out.onnx
"""
import sys

import numpy as np
import onnx
from onnx import TensorProto, helper, numpy_helper

HIDDEN = 1024
VOCAB = 256206


def const(name, value):
    return helper.make_node("Constant", [], [name], name=name, value=numpy_helper.from_array(np.array(value, dtype=np.int64), name + "_v"))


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
        transpose = next(n for n in nodes if w_q in n.output)
        assert transpose.op_type == "Transpose", transpose.op_type
        w_orig = transpose.input[0]  # [vocab, 1024], uint8
        new = [
            const(p + "shape_in", [-1, HIDDEN]),
            const(p + "shape_out", [1, -1, VOCAB]),
            helper.make_node("DynamicQuantizeLinear", [hidden], [p + "hq", p + "hscale", p + "hzp"], name=p + "dql"),
            helper.make_node("Reshape", [p + "hq", p + "shape_in"], [p + "hq2"], name=p + "reshape_in"),  # [n, 1024]
            helper.make_node("Transpose", [p + "hq2"], [p + "hqt"], name=p + "t_in", perm=[1, 0]),  # [1024, n]
            helper.make_node("MatMulInteger", [w_orig, p + "hqt", w_zp, p + "hzp"], [p + "acc"], name=p + "mmi"),  # [vocab, n]
            helper.make_node("Transpose", [p + "acc"], [p + "acct"], name=p + "t_out", perm=[1, 0]),  # [n, vocab]
            helper.make_node("Cast", [p + "acct"], [p + "accf"], name=p + "cast", to=TensorProto.FLOAT),
            helper.make_node("Mul", [p + "hscale", w_scale], [p + "scale"], name=p + "scale"),
            helper.make_node("Mul", [p + "accf", p + "scale"], [p + "scaled"], name=p + "mul"),
            helper.make_node("Reshape", [p + "scaled", p + "shape_out"], list(node.output), name=p + "reshape_out"),  # [1, n, vocab]
        ]
        nodes[idx:idx + 1] = new
        nodes.remove(dq)
        nodes.remove(transpose)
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
