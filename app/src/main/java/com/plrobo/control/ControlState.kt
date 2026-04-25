package com.plrobo.control

data class ControlState(
    var direction: Int = 0,
    var camera: Int = 0,
    var speed: Int = 0
)