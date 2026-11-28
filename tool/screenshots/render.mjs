// Renders every still to ../../screenshots/<id>.webp.
// Usage: npm install && npm run render
import { execFileSync } from 'node:child_process';

const ids = ['hero', 'pick', 'copy', 'list'];
for (const id of ids) {
  execFileSync(
    'npx',
    ['remotion', 'still', 'src/index.ts', id, `../../screenshots/${id}.webp`],
    { stdio: 'inherit', shell: true },
  );
}
