import {
  forwardRef,
  useCallback,
  useEffect,
  useImperativeHandle,
  useRef,
  useState,
} from "react";
import Icon from "../../../components/Icon.jsx";

const time = (seconds) =>
  `${Math.floor(seconds / 60)}:${String(Math.floor(seconds % 60)).padStart(2, "0")}`;

const AudioPlayer = forwardRef(function AudioPlayer({ lesson }, ref) {
  const audio = useRef(null);
  const pulseTimer = useRef(null);
  const [playing, setPlaying] = useState(false);
  const [position, setPosition] = useState(0);
  const [speed, setSpeed] = useState(1);
  const [duration, setDuration] = useState(lesson.durationSeconds);
  const [flash, setFlash] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    if (audio.current) audio.current.playbackRate = speed;
  }, [speed]);
  useEffect(() => {
    const player = audio.current;
    return () => {
      clearTimeout(pulseTimer.current);
      player?.pause();
    };
  }, []);

  const play = useCallback(async (replay = false) => {
    const player = audio.current;
    if (!player) return;
    setError("");
    clearTimeout(pulseTimer.current);
    setFlash(true);
    pulseTimer.current = setTimeout(() => setFlash(false), 100);
    if (player.error) player.load();
    if (replay) {
      player.currentTime = 0;
      setPosition(0);
    }
    if (!replay && !player.paused) {
      player.pause();
      return;
    }
    try {
      await player.play();
    } catch (failure) {
      if (failure.name !== "AbortError")
        setError("Chưa phát được audio. Nhấn nghe lại để thử tiếp.");
    }
  }, []);
  useImperativeHandle(ref, () => ({ replay: () => play(true) }), [play]);

  return (
    <section className="audio-player" aria-label="Trình phát câu tiếng Trung">
      <audio
        ref={audio}
        src={lesson.audioUrl}
        preload="metadata"
        onLoadedMetadata={() => {
          audio.current.playbackRate = speed;
          if (
            Number.isFinite(audio.current.duration) &&
            audio.current.duration > 0
          )
            setDuration(audio.current.duration);
        }}
        onPlay={() => setPlaying(true)}
        onPause={() => setPlaying(false)}
        onEnded={() => setPlaying(false)}
        onTimeUpdate={() => setPosition(audio.current.currentTime)}
        onError={() =>
          setError("Không tải được audio. Nhấn nghe lại để thử tiếp.")
        }
      />
      <div className="audio-row">
        <button
          type="button"
          className={`play-button ${flash ? "is-flashing" : ""}`}
          aria-label={playing ? "Tạm dừng" : "Nghe câu"}
          onClick={() => play()}
        >
          <Icon name={playing ? "pause" : "play"} size={24} />
        </button>
        <div className="waveform-control">
          <div
            className={`waveform ${playing ? "is-playing" : ""}`}
            aria-hidden="true"
          >
            {Array.from({ length: 32 }, (_, index) => (
              <i
                key={index}
                className={index / 32 < position / duration ? "heard" : ""}
                style={{
                  height: `${10 + ((index * 13 + index * index * 7) % 29)}px`,
                }}
              />
            ))}
          </div>
          <input
            className="waveform-seek"
            aria-label="Vị trí phát audio"
            type="range"
            min="0"
            max={duration}
            step="0.01"
            value={Math.min(position, duration)}
            onChange={(event) => {
              audio.current.currentTime = Number(event.target.value);
              setPosition(Number(event.target.value));
            }}
          />
        </div>
        <div className="speed-pills" role="group" aria-label="Tốc độ phát">
          {[0.8, 1, 1.2].map((value) => (
            <button
              type="button"
              key={value}
              aria-pressed={speed === value}
              onClick={() => setSpeed(value)}
            >
              {value.toFixed(1)}x
            </button>
          ))}
        </div>
      </div>
      <div className="audio-caption">
        <span>
          MANDARIN<span className="recording-label"> · GIỌNG NGƯỜI THẬT</span>
        </span>
        <span>
          {time(position)} <span className="muted">/ {time(duration)}</span>
          <button
            type="button"
            className="replay-button"
            aria-label="Nghe lại"
            onClick={() => play(true)}
          >
            <Icon name="replay" size={15} />
          </button>
        </span>
      </div>
      {error && (
        <p role="alert" className="error audio-error">
          {error}
        </p>
      )}
    </section>
  );
});

export default AudioPlayer;
