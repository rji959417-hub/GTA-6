package com.example.game.gl

import android.opengl.GLES20
import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Interleaved VBO/EBO mesh with layout:
 * location 0: vec3 position
 * location 1: vec3 normal
 * location 2: vec2 texcoord
 */
class Mesh(
  vertices: FloatArray,
  indices: ShortArray,
  private val isDynamic: Boolean = false,
) {
  private val vboId: Int
  private val eboId: Int
  private val indexCount: Int = indices.size
  private var vBuf: FloatBuffer

  init {
    val bufs = IntArray(2)
    GLES20.glGenBuffers(2, bufs, 0)
    vboId = bufs[0]
    eboId = bufs[1]

    vBuf =
      ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    vBuf.put(vertices)
    vBuf.position(0)

    val iBuf =
      ByteBuffer.allocateDirect(indices.size * 2)
        .order(ByteOrder.nativeOrder())
        .asShortBuffer()
        .put(indices)
    iBuf.position(0)

    val vUsage = if (isDynamic) GLES20.GL_DYNAMIC_DRAW else GLES20.GL_STATIC_DRAW
    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
    GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertices.size * 4, vBuf, vUsage)

    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, eboId)
    GLES20.glBufferData(
      GLES20.GL_ELEMENT_ARRAY_BUFFER,
      indices.size * 2,
      iBuf,
      GLES20.GL_STATIC_DRAW,
    )

    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
  }

  fun updateVertices(vertices: FloatArray) {
    if (vboId == 0 || !isDynamic) return
    if (vBuf.capacity() < vertices.size) {
      vBuf =
        ByteBuffer.allocateDirect(vertices.size * 4)
          .order(ByteOrder.nativeOrder())
          .asFloatBuffer()
    }
    vBuf.clear()
    vBuf.put(vertices)
    vBuf.position(0)
    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
    val byteCount = vertices.size * 4
    GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, byteCount, null, GLES20.GL_DYNAMIC_DRAW)
    GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, 0, byteCount, vBuf)
    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
  }

  fun draw() {
    if (vboId == 0 || eboId == 0 || indexCount <= 0) return
    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
    val stride = 8 * 4
    GLES20.glEnableVertexAttribArray(0)
    GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, stride, 0)
    GLES20.glEnableVertexAttribArray(1)
    GLES20.glVertexAttribPointer(1, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
    GLES20.glEnableVertexAttribArray(2)
    GLES20.glVertexAttribPointer(2, 2, GLES20.GL_FLOAT, false, stride, 6 * 4)
    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, eboId)
    GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, 0)
  }

  fun drawInstanced(instanceCount: Int) {
    if (vboId == 0 || eboId == 0 || indexCount <= 0 || instanceCount <= 0) return
    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
    val stride = 8 * 4
    GLES20.glEnableVertexAttribArray(0)
    GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, stride, 0)
    GLES20.glEnableVertexAttribArray(1)
    GLES20.glVertexAttribPointer(1, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
    GLES20.glEnableVertexAttribArray(2)
    GLES20.glVertexAttribPointer(2, 2, GLES20.GL_FLOAT, false, stride, 6 * 4)
    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, eboId)
    GLES30.glDrawElementsInstanced(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, 0, instanceCount)
  }

  fun release() {
    GLES20.glDeleteBuffers(2, intArrayOf(vboId, eboId), 0)
  }
}
