import { z } from 'zod';

export const innerTubeBodySchema = z.object({
  context: z.object({
    client: z.object({
      clientName: z.string().min(1),
      clientVersion: z.string().min(1)
    }).passthrough()
  }).passthrough()
}).passthrough();

export function validateBody(schema) {
  return (req, res, next) => {
    const result = schema.safeParse(req.body);
    if (!result.success) {
      return res.status(400).json({
        error: 'Validation Error',
        details: result.error.issues.map((i) => ({
          path: i.path.join('.'),
          message: i.message
        }))
      });
    }
    req.validatedBody = result.data;
    return next();
  };
}
