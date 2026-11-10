import parser from "@typescript-eslint/parser";

export default [
  { ignores: [".next/**", "node_modules/**", "test-results/**", "next-env.d.ts"] },
  {
    files: ["**/*.{ts,tsx,cts,cjs,mjs}"],
    languageOptions: {
      parser,
      ecmaVersion: "latest",
      sourceType: "module",
      parserOptions: { ecmaFeatures: { jsx: true } },
    },
    rules: {
      "constructor-super": "error",
      "no-debugger": "error",
      "no-dupe-args": "error",
      "no-dupe-keys": "error",
      "no-duplicate-case": "error",
      "no-sparse-arrays": "error",
      "no-this-before-super": "error",
      "no-unreachable": "error",
      "no-unsafe-finally": "error",
      "use-isnan": "error",
      "valid-typeof": "error",
    },
  },
];
