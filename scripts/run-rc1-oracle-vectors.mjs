#!/usr/bin/env node
import fs from "node:fs";
import path from "node:path";
import { pathToFileURL } from "node:url";

function fail(message) {
  process.stderr.write(message + "\n");
  process.exit(2);
}

const [sourceRoot, inputPath, outputPath] = process.argv.slice(2);
if (!sourceRoot || !inputPath || !outputPath) {
  fail("usage: run-rc1-oracle-vectors.mjs <verified-source-root> <inputs.json> <output.json>");
}

const evaluatePath = path.join(sourceRoot, "src", "decision", "evaluate.js");
if (!fs.existsSync(evaluatePath)) fail("verified evaluate.js is missing");

const vectors = JSON.parse(fs.readFileSync(inputPath, "utf8"));
if (!Array.isArray(vectors) || vectors.length === 0) fail("parity input corpus must be a non-empty JSON array");

const moduleUrl = pathToFileURL(evaluatePath).href;
const mod = await import(moduleUrl);
const evaluator =
  (typeof mod.evaluateSymbol === "function" && mod.evaluateSymbol) ||
  (typeof mod.evaluate === "function" && mod.evaluate) ||
  (typeof mod.default === "function" && mod.default);

if (!evaluator) {
  fail("frozen evaluate.js exposes no supported evaluator export (evaluateSymbol/evaluate/default)");
}

function normalize(snapshotId, raw) {
  const status = raw?.setupStatus ?? raw?.status;
  const direction = raw?.direction;
  const score = raw?.score;
  const target3Feasible = raw?.target3Feasible ?? raw?.target3?.feasible;
  const target4Feasible = raw?.target4Feasible ?? raw?.target4?.feasible;
  const reasonCodes = raw?.reasonCodes ?? raw?.reasons;

  if (typeof snapshotId !== "string" || snapshotId.length === 0) fail("vector snapshotId is missing");
  if (typeof status !== "string") fail("oracle output missing setupStatus/status for " + snapshotId);
  if (typeof direction !== "string") fail("oracle output missing direction for " + snapshotId);
  if (!Number.isInteger(score)) fail("oracle output missing integer score for " + snapshotId);
  if (typeof target3Feasible !== "boolean") fail("oracle output missing target3 feasibility for " + snapshotId);
  if (typeof target4Feasible !== "boolean") fail("oracle output missing target4 feasibility for " + snapshotId);
  if (!Array.isArray(reasonCodes) || reasonCodes.some(x => typeof x !== "string")) {
    fail("oracle output missing ordered reason codes for " + snapshotId);
  }

  return {
    snapshotId,
    setupStatus: status,
    score,
    direction,
    target3Feasible,
    target4Feasible,
    reasonCodes
  };
}

const outputs = [];
for (const vector of vectors) {
  if (!vector || typeof vector !== "object") fail("invalid parity vector");
  const snapshotId = vector.snapshotId;
  const input = vector.input;
  const raw = await evaluator(input);
  outputs.push(normalize(snapshotId, raw));
}

fs.writeFileSync(outputPath, JSON.stringify(outputs, null, 2) + "\n");
